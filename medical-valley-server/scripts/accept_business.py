#!/usr/bin/env python3
"""Representative HTTP workflows against an explicitly selected disposable local database.
Creates synthetic records; run only with a backend already bound to the verified review schema.
Credentials/session files must stay outside the repository and are never included in reports.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import date
import json
from pathlib import Path
import re
import secrets
import urllib.error
import urllib.parse
import urllib.request
import uuid


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', required=True)
    parser.add_argument('--database-url', required=True)
    parser.add_argument('--credentials', type=Path, required=True)
    parser.add_argument('--output-dir', type=Path, required=True)
    args = parser.parse_args()
    base = urllib.parse.urlsplit(args.base_url)
    if base.scheme != 'http' or base.hostname != '127.0.0.1' or not base.port or base.path not in ('', '/') or base.query or base.fragment:
        parser.error('Use an explicitly selected local review backend URL')
    target = re.fullmatch(r'jdbc:mysql://127\.0\.0\.1:(\d+)/(medical_valley_review_[A-Za-z0-9_]+)\?.+', args.database_url)
    if not target or target[1] == '3306':
        parser.error('Use a verified disposable schema on a separate port, never the business database')
    repository = Path(__file__).resolve().parents[2]
    if args.output_dir.resolve().is_relative_to(repository):
        parser.error('Keep temporary credentials/session output outside the repository')
    args.output_dir.mkdir(parents=True, exist_ok=True)
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    checks = []

    def request(method, path, token=None, body=None):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        req = urllib.request.Request(args.base_url.rstrip('/') + path,
                                     data=json.dumps(body).encode() if body is not None else None,
                                     headers=headers, method=method)
        try:
            with opener.open(req, timeout=20) as response:
                return response.status, json.load(response)
        except urllib.error.HTTPError as error:
            return error.code, json.loads(error.read())

    def expect(name, method, path, token=None, body=None, status=200):
        code, envelope = request(method, path, token, body)
        assert code == status, f'{name}: expected HTTP {status}, got {code}'
        assert envelope['success'] == (status < 400), f'{name}: inconsistent envelope'
        checks.append({'check': name, 'status': code})
        return envelope.get('data')

    def verify(name, condition):
        assert condition, name
        checks.append({'check': name, 'passed': True})

    credentials = json.loads(args.credentials.read_text())
    tokens = {role: expect(role + ' login', 'POST', '/api/auth/login', body=credentials[role])['token']
              for role in ('super', 'park', 'property')}
    run_id = uuid.uuid4().hex[:10]
    company = '隔离验收医疗企业_' + run_id
    password = secrets.token_urlsafe(18)
    users = {}
    accounts = {}
    for who in ('a', 'b'):
        account = 'accept_' + run_id + '_' + who
        payload = {'account': account, 'password': password, 'enterpriseName': company,
                   'contactName': '合成测试联系人', 'phone': '13800000000'}
        users[who] = expect(who + ' register', 'POST', '/api/settlement/auth/register', body=payload)
        login = expect(who + ' login', 'POST', '/api/settlement/auth/login', body={'account': account, 'password': password})
        users[who]['token'] = login['token']
        accounts[who] = {'account': account, 'password': password}
    a, b = (users[who]['token'] for who in ('a', 'b'))
    apply_payload = {'enterpriseName': company, 'contactName': '合成测试联系人', 'contactPhone': '13800000000',
                     'industry': '医疗器械', 'scale': '20-50人', 'address': '隔离测试地址', 'description': '仅用于验收的合成数据'}
    expect('invalid apply rejected', 'POST', '/api/settlement/apply/submit', a, {**apply_payload, 'contactPhone': 'bad'}, 400)
    submitted = expect('A submits apply', 'POST', '/api/settlement/apply/submit', a, apply_payload)
    apply_id = submitted['applyId']
    expect('duplicate pending apply rejected', 'POST', '/api/settlement/apply/submit', a, apply_payload, 400)
    verify('B cannot see A apply despite same company name', expect('B apply list', 'GET', '/api/settlement/apply/list', b)['total'] == 0)
    item = expect('admin reads apply', 'GET', '/api/applies/' + str(apply_id), tokens['park'])
    approval = {key: item[key] for key in ('name', 'contact', 'phone', 'applyDate')}
    approval.update(status='approved', reason='隔离验收：已核实合成资料与测试联系人授权')
    expect('property cannot approve', 'PUT', '/api/applies/' + str(apply_id), tokens['property'], approval, 403)
    expect('park approves and verifies', 'PUT', '/api/applies/' + str(apply_id), tokens['park'], approval)
    profile = expect('A profile after approval', 'GET', '/api/settlement/profile', a)
    verify('A verified after approval', profile['enterpriseVerified'])
    verify('B remains unverified', not expect('B profile', 'GET', '/api/settlement/profile', b)['enterpriseVerified'])
    rows = expect('find verified account', 'GET', '/api/enterprise-accounts?keyword=' + accounts['a']['account'], tokens['park'])['records']
    actor = next(row for row in rows if row['account'] == accounts['a']['account'])
    enterprise_id = actor['enterpriseId']
    audits = expect('verification audit', 'GET', f"/api/enterprise-accounts/{actor['id']}/audits", tokens['park'])
    verify('audit links approval and evidence', any(row.get('applyId') == apply_id and row.get('evidence') == approval['reason'] for row in audits['records']))
    expect('property cannot query verification targets', 'GET', '/api/enterprise-accounts/targets', tokens['property'], status=403)
    expect('property cannot write verification', 'POST', f"/api/enterprise-accounts/{actor['id']}/verify", tokens['property'],
           {'enterpriseId': enterprise_id, 'expectedRevision': actor['revision'], 'evidence': '合成越权探针'}, 403)
    expect('create synthetic contract', 'POST', '/api/contracts', tokens['park'],
           {'contractNo': 'ACCEPT-' + run_id, 'enterpriseId': enterprise_id, 'contractType': 'lease',
            'signingDate': date.today().isoformat(), 'expireDate': '2099-12-31', 'status': 'active', 'amount': 100})
    verify('A sees contract', expect('A contract list', 'GET', '/api/settlement/contracts/list', a)['total'] == 1)
    verify('B cannot inherit same-name contract', expect('B forged enterprise query', 'GET', f'/api/settlement/contracts/list?enterpriseId={enterprise_id}', b)['total'] == 0)
    expect('park token denied settlement domain', 'GET', '/api/settlement/profile', tokens['super'], status=401)
    expect('settlement token denied park domain', 'GET', '/api/admins', a, status=401)
    expect('property denied admin list', 'GET', '/api/admins', tokens['property'], status=403)
    expect('anonymous denied admin list', 'GET', '/api/admins', status=401)

    repair_payload = {'repairType': 'ac', 'content': '隔离验收空调检修_' + run_id, 'reporter': '合成测试联系人', 'phone': '13800000000', 'requestId': str(uuid.uuid4())}
    with ThreadPoolExecutor(max_workers=4) as pool:
        responses = list(pool.map(lambda _: request('POST', '/api/settlement/repairs/submit', a, repair_payload), range(4)))
    verify('four concurrent repair retries succeed', all(code == 200 for code, _ in responses))
    repair_id = responses[0][1]['data']['id']
    verify('four retries create one repair', all(result['data']['id'] == repair_id for _, result in responses))
    expect('same repair key different body rejected', 'POST', '/api/settlement/repairs/submit', a, {**repair_payload, 'content': '冲突内容'}, 409)
    verify('A has exactly one repair', expect('A repairs', 'GET', '/api/settlement/repairs/list', a)['total'] == 1)
    verify('B cannot see A repair', expect('B repairs', 'GET', '/api/settlement/repairs/list', b)['total'] == 0)
    repair = expect('property reads repair', 'GET', f'/api/repairs/{repair_id}', tokens['property'])
    update = {key: repair.get(key) for key in ('type', 'content', 'reporter', 'phone', 'submitTime')}
    update.update(status='processing', handler='隔离测试物业', progress=50, expectedRevision=repair['revision'])
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda _: request('PUT', f'/api/repairs/{repair_id}', tokens['property'], update), range(2)))
    verify('parallel updates accept one and reject stale revision', sorted(code for code, _ in results) == [200, 409])
    current = expect('read latest repair revision', 'GET', f'/api/repairs/{repair_id}', tokens['property'])
    completed = expect('complete repair', 'PUT', f'/api/repairs/{repair_id}', tokens['property'], {**update, 'status': 'completed', 'progress': 100, 'expectedRevision': current['revision']})
    expect('completed repair cannot reopen', 'PUT', f'/api/repairs/{repair_id}', tokens['property'], {**update, 'expectedRevision': completed['revision']}, 400)
    verify('enterprise sees completed repair', expect('A repairs after completion', 'GET', '/api/settlement/repairs/list', a)['records'][0]['status'] == 'completed')

    original = '隔离验收设施建议_' + run_id
    feedback = expect('A submits feedback', 'POST', '/api/settlement/feedbacks/submit', a, {'feedbackType': 'facility', 'content': original})
    feedback_id = feedback['id']
    detail = expect('property reads feedback', 'GET', '/api/feedbacks/' + feedback_id, tokens['property'])
    reply = {key: detail.get(key) for key in ('userName', 'type', 'content', 'submitTime')}
    reply.update(status='replied', processTime=1, replyContent='')
    expect('reply without content rejected', 'PUT', '/api/feedbacks/' + feedback_id, tokens['property'], reply, 400)
    reply['replyContent'] = '已收到建议，隔离测试物业已安排核查。'
    expect('property saves feedback reply', 'PUT', '/api/feedbacks/' + feedback_id, tokens['property'], {**reply, 'content': '不应覆盖原始反馈'})
    visible = expect('A feedback after reply', 'GET', '/api/settlement/feedbacks/list', a)['records'][0]
    verify('original feedback preserved and reply visible', visible['content'] == original and visible['replyContent'] == reply['replyContent'] and visible['status'] == 'replied')
    verify('B cannot see A feedback', expect('B feedback list', 'GET', '/api/settlement/feedbacks/list', b)['total'] == 0)
    profile_before = expect('A contact before update', 'GET', '/api/settlement/profile', a)
    expect('A updates synthetic contact', 'PUT', '/api/settlement/profile', a, {'contactName': '验收联系更新', 'phone': '13900000000'})
    verify('contact persisted across reads', expect('A contact after update', 'GET', '/api/settlement/profile', a)['contactName'] == '验收联系更新')
    expect('A restores synthetic contact', 'PUT', '/api/settlement/profile', a, {'contactName': profile_before['contactName'], 'phone': profile_before['phone']})
    # A separate session exercises logout while retaining the workflow session for browser checks.
    session = expect('temporary session login', 'POST', '/api/auth/login', body=credentials['park'])
    expect('logout temporary session', 'POST', '/api/auth/logout', session['token'])
    expect('logged out token denied', 'GET', '/api/auth/me', session['token'], status=401)
    report = {'database': target[2], 'databasePort': int(target[1]), 'run': run_id, 'checks': checks,
              'records': {'apply': apply_id, 'enterprise': enterprise_id, 'repair': repair_id, 'feedback': feedback_id}}
    (args.output_dir / 'http-results.json').write_text(json.dumps(report, ensure_ascii=False, indent=2))
    private = args.output_dir / 'browser-actors.json'
    private.write_text(json.dumps({'management': credentials, 'enterprise': accounts, 'users': users}, ensure_ascii=False))
    private.chmod(0o600)
    print(f'PASS: {len(checks)} HTTP/status/business assertions; report contains no credentials.')


if __name__ == '__main__':
    main()
