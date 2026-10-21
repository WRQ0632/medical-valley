#!/usr/bin/env python3
"""Real HTTP draft/material regression against an independently verified disposable backend.
No database connection or model request is made by this script. All files/accounts are synthetic.
"""
import argparse
import base64
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import re
import secrets
import urllib.error
import urllib.parse
import urllib.request
import uuid


def pdf_fixture():
    """Small valid text PDF; generated from scratch, with no customer document content."""
    stream = b'BT /F1 12 Tf 40 120 Td (Synthetic review document) Tj ET'
    objects = [b'<< /Type /Catalog /Pages 2 0 R >>',
               b'<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
               b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 200] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
               b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
               b'<< /Length ' + str(len(stream)).encode() + b' >>\nstream\n' + stream + b'\nendstream']
    result = b'%PDF-1.4\n'; offsets = []
    for i, value in enumerate(objects, 1):
        offsets.append(len(result)); result += f'{i} 0 obj\n'.encode() + value + b'\nendobj\n'
    start = len(result)
    result += b'xref\n0 6\n0000000000 65535 f \n' + b''.join(f'{n:010} 00000 n \n'.encode() for n in offsets)
    return result + f'trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n{start}\n%%EOF\n'.encode()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ('base-url', 'database-url', 'credentials', 'output-dir'):
        parser.add_argument('--' + option, required=True)
    args = parser.parse_args()
    host = urllib.parse.urlsplit(args.base_url)
    db = re.fullmatch(r'jdbc:mysql://127\.0\.0\.1:(\d+)/(medical_valley_review_[A-Za-z0-9_]+)\?.+', args.database_url)
    if host.scheme != 'http' or host.hostname != '127.0.0.1' or not host.port or host.path not in ('', '/') or host.query or host.fragment:
        parser.error('Explicit local review backend required')
    if not db or db[1] == '3306': parser.error('Verified isolated schema and separate DB port required')
    output = Path(args.output_dir)
    if output.resolve().is_relative_to(Path(__file__).resolve().parents[2]):
        parser.error('Credentials/session output must stay outside the repository')
    output.mkdir(parents=True, exist_ok=True)
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    checks = []

    def raw(method, path, token=None, body=None, file=None, fields=None):
        headers = {}
        if token: headers['Authorization'] = 'Bearer ' + token
        if file:
            boundary = 'review-' + uuid.uuid4().hex
            data = b''
            for key, value in (fields or {}).items():
                data += f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"\r\n\r\n{value}\r\n'.encode()
            name, mime, content = file
            data += f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{name}"\r\nContent-Type: {mime}\r\n\r\n'.encode() + content + f'\r\n--{boundary}--\r\n'.encode()
            headers['Content-Type'] = 'multipart/form-data; boundary=' + boundary
        else:
            data = json.dumps(body).encode() if body is not None else None
            headers['Content-Type'] = 'application/json'
        req = urllib.request.Request(args.base_url.rstrip('/') + path, data=data, headers=headers, method=method)
        try:
            response = opener.open(req, timeout=30)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            return response.code, response.headers, response.read()

    def expect(name, method, path, token=None, body=None, status=200, file=None, fields=None, binary=None):
        code, headers, data = raw(method, path, token, body, file, fields)
        assert code == status, f'{name}: expected {status}, got {code}'
        checks.append({'check': name, 'status': code})
        if binary is not None:
            assert data == binary, name + ': downloaded bytes differ'
            assert 'attachment' in headers.get('Content-Disposition', ''), name + ': missing attachment disposition'
            return data
        envelope = json.loads(data)
        assert envelope['success'] == (status < 400), name + ': inconsistent envelope'
        return envelope.get('data')

    def verify(name, condition):
        assert condition, name
        checks.append({'check': name, 'passed': True})

    credentials = json.loads(Path(args.credentials).read_text())
    admin = expect('park login', 'POST', '/api/auth/login', body=credentials['park'])['token']
    property_token = expect('property login', 'POST', '/api/auth/login', body=credentials['property'])['token']
    run = uuid.uuid4().hex[:10]
    accounts = {}; users = {}
    for who in ('a', 'b', 'c'):
        account = 'material_' + run + '_' + who; password = secrets.token_urlsafe(18)
        accounts[who] = {'account': account, 'password': password}
        users[who] = expect(who + ' register', 'POST', '/api/settlement/auth/register', body={**accounts[who], 'enterpriseName': '材料验收同名企业_' + run, 'contactName': '合成材料联系人', 'phone': '13800000000'})
    a, b, c = (users[who]['token'] for who in ('a', 'b', 'c'))
    root = '/api/settlement/apply/tasks'
    task = expect('create A draft', 'POST', root, a); path = root + '/' + task['id']
    verify('editing create reuses same draft', expect('repeat create', 'POST', root, a)['id'] == task['id'])
    verify('other same-name account has no draft', expect('B latest', 'GET', root + '/latest', b) is None)
    task = expect('save incomplete draft', 'PUT', path, a, {'expectedRevision': task['revision'], 'payload': {'enterpriseName': '材料验收企业_' + run, 'contactName': '', 'contactPhone': ''}})
    verify('saved incomplete fields survive reload', expect('reload A', 'GET', path, a)['payload']['contactName'] == '')
    expect('stale save rejected', 'PUT', path, a, {'expectedRevision': 0, 'payload': task['payload']}, 400)
    expect('incomplete submit rejected', 'POST', path + '/submit', a, {'expectedRevision': task['revision'], 'confirmed': True}, 400)
    payload = {'enterpriseName': '材料验收企业_' + run, 'contactName': '合成材料联系人', 'contactPhone': '13800000000', 'industry': '医疗器械', 'scale': '20-50人', 'address': '隔离测试地址', 'description': '合成材料验收'}
    task = expect('save complete draft', 'PUT', path, a, {'expectedRevision': task['revision'], 'payload': payload})
    pdf = pdf_fixture()
    png = base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a5WQAAAAASUVORK5CYII=')
    (output/'review.pdf').write_bytes(pdf); (output/'review.png').write_bytes(png)
    for name, mime, data, status in [('empty.pdf', 'application/pdf', b'', 400), ('wrong.docx', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', b'test', 400), ('wrong.pdf', 'text/plain', b'test', 400), ('oversized.png', 'image/png', png + bytes(5*1024*1024 + 1-len(png)), 413)]:
        expect('reject ' + name, 'POST', path + '/materials', a, status=status, file=(name, mime, data), fields={'expectedRevision': task['revision'], 'category': 'other'})
    unchanged = expect('reload after rejected files', 'GET', path, a)
    verify('failed uploads do not mutate revision/materials', unchanged['revision'] == task['revision'] and unchanged['materials'] == [])
    expect('invalid category rejected', 'POST', path + '/materials', a, status=400, file=('review.png', 'image/png', png), fields={'expectedRevision': task['revision'], 'category': 'invalid'})
    task = expect('upload valid PDF', 'POST', path + '/materials', a, file=('review.pdf', 'application/pdf', pdf), fields={'expectedRevision': task['revision'], 'category': 'business_license'})
    material = task['materials'][0]; download = path + f"/materials/{material['id']}/download"
    verify('PDF text extracted locally', material['recognitionStatus'] == 'text_extracted')
    expect('draft original byte match', 'GET', download, a, binary=pdf)
    for method, endpoint, body, file, fields in [('GET', path, None, None, None), ('GET', download, None, None, None), ('PUT', path, {'expectedRevision': task['revision'], 'payload': payload}, None, None), ('POST', path + '/materials', None, ('review.png','image/png',png), {'expectedRevision': task['revision'], 'category': 'other'}), ('DELETE', path + f"/materials/{material['id']}?expectedRevision={task['revision']}", None, None, None), ('DELETE', path + f"?expectedRevision={task['revision']}", None, None, None)]:
        expect('cross-account ' + method + ' rejected', method, endpoint, b, body, 400, file, fields)
    expect('park token cannot download enterprise draft', 'GET', download, admin, status=401)
    for i in range(3):
        task = expect('upload PNG ' + str(i), 'POST', path + '/materials', a, file=(f'review-{i}.png','image/png',png), fields={'expectedRevision': task['revision'], 'category': 'other'})
    with ThreadPoolExecutor(max_workers=2) as pool:
        responses = list(pool.map(lambda i: raw('POST', path + '/materials', a, file=(f'race-{i}.png','image/png',png), fields={'expectedRevision': task['revision'], 'category': 'other'}), range(2)))
    verify('same revision concurrent upload has one winner', sorted(code for code, _, _ in responses) == [200,400])
    task = expect('reload at count limit', 'GET', path, a)
    verify('concurrent uploads cap at five', len(task['materials']) == 5)
    expect('sixth file rejected', 'POST', path + '/materials', a, status=400, file=('sixth.png','image/png',png), fields={'expectedRevision': task['revision'], 'category': 'other'})
    remove_id = task['materials'][-1]['id']
    task = expect('remove own draft file', 'DELETE', path + f"/materials/{remove_id}?expectedRevision={task['revision']}", a)
    expect('removed original no longer downloadable', 'GET', path + f'/materials/{remove_id}/download', a, status=400)
    with ThreadPoolExecutor(max_workers=2) as pool:
        responses = list(pool.map(lambda i: raw('PUT', path, a, {'expectedRevision': task['revision'], 'payload': {**payload, 'description': 'writer-' + str(i)}}), range(2)))
    verify('concurrent draft save rejects stale writer', sorted(code for code, _, _ in responses) == [200,400])
    task = expect('reload winning saved fields', 'GET', path, a)
    expect('unconfirmed submit rejected', 'POST', path + '/submit', a, {'expectedRevision': task['revision'], 'confirmed': False}, 400)
    with ThreadPoolExecutor(max_workers=2) as pool:
        responses = list(pool.map(lambda _: raw('POST', path + '/submit', a, {'expectedRevision': task['revision'], 'confirmed': True}), range(2)))
    verify('parallel confirmed submissions both succeed', all(code == 200 for code, _, _ in responses))
    submitted = json.loads(responses[0][2])['data']; apply_id = submitted['applyId']
    verify('parallel submit reuses one application', all(json.loads(data)['data']['applyId'] == apply_id for _, _, data in responses))
    verify('one formal application created', expect('A application list', 'GET', '/api/settlement/apply/list', a)['total'] == 1)
    copied = expect('formal copied materials', 'GET', f'/api/settlement/apply/{apply_id}/materials', a)
    verify('copied materials not duplicated', len(copied) == len(task['materials']) == 4)
    formal = next(m for m in copied if m['fileName'] == 'review.pdf')
    formal_download = f"/api/settlement/apply/{apply_id}/materials/{formal['id']}/download"
    expect('formal byte match', 'GET', formal_download, a, binary=pdf)
    expect('admin formal byte match', 'GET', f"/api/applies/{apply_id}/materials/{formal['id']}/download", admin, binary=pdf)
    admin_materials = f'/api/applies/{apply_id}/materials'
    admin_download = admin_materials + f"/{formal['id']}/download"
    expect('property apply:view allows reading material metadata', 'GET', admin_materials, property_token)
    expect('property apply:view allows downloading original', 'GET', admin_download, property_token, binary=pdf)
    expect('enterprise token cannot download via admin domain', 'GET', admin_download, a, status=401)
    expect('anonymous cannot download via admin domain', 'GET', admin_download, status=401)
    expect('B cannot list formal materials', 'GET', f'/api/settlement/apply/{apply_id}/materials', b, status=400)
    expect('B cannot download formal original', 'GET', formal_download, b, status=400)
    expect('submitted draft original retained', 'GET', download, a, binary=pdf)
    for method, endpoint, body, file, fields in [('PUT', path, {'expectedRevision': submitted['revision'], 'payload': payload}, None, None), ('POST', path + '/materials', None, ('review.png','image/png',png), {'expectedRevision': submitted['revision'], 'category': 'other'}), ('DELETE', path + f"/materials/{material['id']}?expectedRevision={submitted['revision']}", None, None, None), ('DELETE', path + f"?expectedRevision={submitted['revision']}", None, None, None)]:
        expect('submitted draft immutable ' + method, method, endpoint, a, body, 400, file, fields)
    retried = expect('lost response submit safely retried', 'POST', path + '/submit', a, {'expectedRevision': 0, 'confirmed': False})
    verify('submit retry returns original application', retried['applyId'] == apply_id)
    expect('pending application accepts fifth material', 'POST', f'/api/settlement/apply/{apply_id}/materials', a, file=('supplement.png','image/png',png))
    expect('formal sixth material rejected', 'POST', f'/api/settlement/apply/{apply_id}/materials', a, status=400, file=('sixth.png','image/png',png))
    current = expect('admin reads application', 'GET', f'/api/applies/{apply_id}', admin)
    approval = {key:current[key] for key in ('name','contact','phone','applyDate')}
    expect('approve synthetic application', 'PUT', f'/api/applies/{apply_id}', admin, {**approval,'status':'approved','reason':'隔离材料验收：合成授权已核对'})
    expect('approved application refuses supplements', 'POST', f'/api/settlement/apply/{apply_id}/materials', a, status=400, file=('after-approval.png','image/png',png))
    expect('approved application keeps downloads', 'GET', formal_download, a, binary=pdf)
    boundary = expect('create C boundary draft', 'POST', root, c); boundary_path = root + '/' + boundary['id']
    limit_png = png + bytes(5*1024*1024-len(png))
    boundary = expect('exact 5 MiB file accepted', 'POST', boundary_path + '/materials', c, file=('boundary.png','image/png',limit_png), fields={'expectedRevision':boundary['revision'],'category':'other'})
    expect('boundary bytes intact', 'GET', boundary_path + f"/materials/{boundary['materials'][0]['id']}/download", c, binary=limit_png)
    expect('stale draft deletion rejected', 'DELETE', boundary_path + '?expectedRevision=0', c, status=400)
    expect('delete own editing draft and files', 'DELETE', boundary_path + f"?expectedRevision={boundary['revision']}", c)
    expect('deleted task cannot be read', 'GET', boundary_path, c, status=400)
    verify('deleted task does not reappear', expect('C latest after deletion', 'GET', root + '/latest', c) is None)
    browser = expect('prepare B browser draft', 'POST', root, b)
    browser = expect('save B browser payload', 'PUT', root + '/' + browser['id'], b, {'expectedRevision':browser['revision'],'payload':{**payload,'enterpriseName':'材料浏览器验收_' + run}})
    report = {'database':db[2], 'databasePort':int(db[1]), 'run':run, 'checks':checks, 'records':{'task':task['id'],'apply':apply_id,'browserTask':browser['id']},'fixtureSHA256':{'pdf':hashlib.sha256(pdf).hexdigest(),'png':hashlib.sha256(png).hexdigest()}}
    (output/'materials-results.json').write_text(json.dumps(report,ensure_ascii=False,indent=2))
    private = output/'browser-actors.json';private.write_text(json.dumps({'management':credentials,'enterprise':accounts,'users':users},ensure_ascii=False));private.chmod(0o600)
    print(f'PASS: {len(checks)} draft/material HTTP and business assertions; no model requests.')


if __name__ == '__main__':
    main()
