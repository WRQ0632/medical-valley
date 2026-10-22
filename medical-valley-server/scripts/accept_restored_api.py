#!/usr/bin/env python3
"""Exercise synthetic restored sessions, documents and drafts on a separately verified local backend."""
import argparse
import hashlib
import json
from pathlib import Path
import urllib.error
import urllib.parse
import urllib.request

from review_db import ReviewDatabase, output_directory, review_schema
from accept_ci_restored_http import NoRedirect


def recover_admin_session(call, actors):
    """Exercise the real change-password lifecycle, never clear flags via fixture SQL."""
    token = actors['parkToken']
    current = call('restored admin session is readable', '/api/auth/me', token)
    if current.get('passwordChangeRequired') is not True:
        raise AssertionError('restored legacy admin payload must reflect persistent required state')
    call('restricted restored admin cannot access business', '/api/ai/knowledge/documents', token,
         status=403, expected_code='PASSWORD_CHANGE_REQUIRED')
    call('restored admin completes own password change', '/api/auth/password', token, method='PUT',
         body={'oldPassword': actors['parkPassword'], 'newPassword': actors['parkNextPassword']})
    call('own password change revokes restored admin token', '/api/auth/me', token, status=401)
    login = call('restored admin logs in with changed password', '/api/auth/login', method='POST',
                 body={'username': actors['parkAccount'], 'password': actors['parkNextPassword']})
    if login['user'].get('passwordChangeRequired') is not False:
        raise AssertionError('successful self-change must clear persistent required state')
    return login['token']


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', required=True)
    parser.add_argument('--restore-config', required=True)
    parser.add_argument('--schema', required=True)
    parser.add_argument('--actors-file', required=True)
    parser.add_argument('--output-dir', required=True)
    args = parser.parse_args()
    url = urllib.parse.urlsplit(args.base_url)
    if (url.scheme != 'http' or url.hostname != '127.0.0.1' or not url.port
            or url.path not in ('', '/') or url.query or url.fragment or url.username or url.password):
        parser.error('Explicit local isolated backend required')
    schema = review_schema(args.schema)
    if not schema.endswith('_restored'):
        parser.error('Only a synthetic rehearsal restored schema is allowed')
    db = ReviewDatabase(args.restore_config)
    db.verify()
    output = output_directory(args.output_dir)
    actors_path = Path(args.actors_file)
    if actors_path.stat().st_mode & 0o077:
        raise ValueError('Synthetic actors file must have mode 600')
    actors = json.loads(actors_path.read_text())
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    checks = []

    def call(name, path, token=None, *, method='GET', body=None, status=200, binary_hash=None, expected_code=None):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        request = urllib.request.Request(args.base_url.rstrip('/') + path, method=method, headers=headers,
                                         data=json.dumps(body).encode() if body is not None else None)
        try:
            response = opener.open(request, timeout=20)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            if response.status != status:
                raise AssertionError(name + ': unexpected HTTP status ' + str(response.status))
            data = response.read()
        checks.append(name)
        if binary_hash:
            if hashlib.sha256(data).hexdigest() != binary_hash:
                raise AssertionError(name + ': original bytes differ')
            return data
        value = json.loads(data)
        if expected_code is not None and value.get('code') != expected_code:
            raise AssertionError(name + ': error code differs')
        if value.get('success') != (status < 400):
            raise AssertionError(name + ': envelope differs')
        return value.get('data')

    def verify(name, condition):
        if not condition:
            raise AssertionError(name)
        checks.append(name)

    verified, editing, park = (actors[key] for key in ('verifiedToken', 'editingToken', 'parkToken'))
    health = call('restored backend health', '/api/health')
    verify('AI remains disabled after restore', health['ai'] == 'disabled')
    profile = call('restored enterprise session is readable', '/api/settlement/profile', verified)
    verify('restored account remains verified', profile['enterpriseVerified']
           and db.execute('SELECT enterprise_id FROM mv_enterprise_user WHERE id=901;', schema) == '1')
    park = recover_admin_session(call, actors)
    task = call('editing task is recoverable', '/api/settlement/apply/tasks/latest', editing)
    verify('draft payload revision and owner attachment retained', task['id'] == actors['editingTask']
           and task['revision'] == 3 and task['payload']['description'] == '草稿内容🧪' and len(task['materials']) == 1)
    root = '/api/settlement/apply/tasks/' + task['id']
    call('draft original matches backup fixture', root + f"/materials/{task['materials'][0]['id']}/download", editing, binary_hash=actors['pdfSHA256'])
    call('different owner cannot read restored draft', root, verified, status=400)
    submitted = call('submitted task remains submitted', '/api/settlement/apply/tasks/' + actors['submittedTask'], verified)
    verify('submitted task points at original application', submitted['status'] == 'submitted' and submitted['applyId'] == 1)
    materials = call('formal materials are visible to verified owner', '/api/settlement/apply/1/materials', verified)
    formal = f"/api/applies/1/materials/{materials[0]['id']}/download"
    call('admin formal original matches backup fixture', formal, park, binary_hash=actors['pdfSHA256'])
    call('unrelated restored account cannot read formal materials', '/api/settlement/apply/1/materials', editing, status=400)
    conversations = call('chat index is retained without model requests', '/api/settlement/ai/conversations', verified)
    verify('conversation count and title preserved', len(conversations) == 1 and conversations[0]['title'] == '合成恢复会话')
    documents = call('knowledge metadata is retained', '/api/ai/knowledge/documents', park)['records']
    call('knowledge original bytes retained', f"/api/ai/knowledge/documents/{documents[0]['id']}/download", park,
         binary_hash=db.execute('SELECT LOWER(SHA2(original_file,256)) FROM mv_knowledge_document;', schema))
    saved = call('restored draft can still save with expected revision', root, editing, method='PUT',
                 body={'expectedRevision': task['revision'], 'payload': {**task['payload'], 'description': '恢复后保存🧪'}})
    verify('save advances revision', saved['revision'] == 4 and saved['payload']['description'] == '恢复后保存🧪')
    call('old restored draft revision is rejected', root, editing, method='PUT',
         body={'expectedRevision': 3, 'payload': task['payload']}, status=400)
    verify('generator high watermark survives restore', db.execute("SELECT value FROM mv_id_generator WHERE name='apply';", schema) == '9000')
    verify('verification audit remains linked', db.execute('SELECT COUNT(*) FROM mv_enterprise_verification_audit WHERE user_id=901 AND apply_id=1 AND after_verified=1;', schema) == '1')
    verify('notice read state and receipt preserved', db.execute('SELECT COUNT(*) FROM mv_notice_read_state WHERE user_id=6 AND notice_id=1;', schema) == '1'
           and db.execute("SELECT COUNT(*) FROM mv_repair_submission WHERE user_type='settlement' AND user_id=901;", schema) == '1')
    # Runbook policy: an old backup may resurrect revoked sessions. Force re-login
    # before opening traffic. This deletion is only on this synthetic restored schema.
    db.execute('DELETE FROM mv_session;', schema)
    call('rollback policy revokes restored enterprise session', '/api/settlement/profile', verified, status=401)
    call('rollback policy revokes restored editing session', '/api/settlement/profile', editing, status=401)
    call('rollback policy revokes restored admin session', '/api/auth/me', park, status=401)
    login = call('fresh login works with restored password hash', '/api/settlement/auth/login', method='POST',
                 body={'account': 'restore_verified', 'password': actors['verifiedPassword']})
    fresh = login['token']
    profile = call('new session works after restored sessions reset', '/api/settlement/profile', fresh)
    verify('fresh login retains verified ownership', profile['enterpriseVerified']
           and login['user']['enterpriseUserId'] == 901)
    call('fresh session can log out', '/api/settlement/auth/logout', fresh, method='POST')
    call('logged out fresh session is rejected', '/api/settlement/profile', fresh, status=401)
    report = {'schema': schema, 'checks': checks, 'passed': len(checks), 'realModelCalls': 0,
              'sessionResetOnlyOnSyntheticRestore': True}
    (output / 'restored-api-results.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'passed': len(checks)}))


if __name__ == '__main__':
    main()
