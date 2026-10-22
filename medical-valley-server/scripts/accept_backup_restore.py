#!/usr/bin/env python3
"""Create synthetic 25-table data, dump it, and restore to a different disposable instance.

Never accepts an existing backup or existing schema. No model requests are made.
Both instance configurations must pass review_db's transport and identity checks.
"""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re
import secrets
import uuid

from accept_materials import pdf_fixture
from review_db import ReviewDatabase, output_directory, private_json, review_schema, schema_snapshot


def literal(value):
    """Use UTF-8 hex literals; no SQL interpolation of quotes, slashes or secrets."""
    return "CONVERT(X'" + value.encode().hex() + "' USING utf8mb4)"


def synthetic_password_hash(password):
    salt = secrets.token_bytes(16)
    return 'pbkdf2$120000$' + base64.b64encode(salt).decode() + '$' + base64.b64encode(
        hashlib.pbkdf2_hmac('sha256', password.encode(), salt, 120000)).decode()


def seed(db, schema, private):
    pdf = pdf_fixture() + bytes(range(256)) * 16
    original = '合成恢复资料，保留引号\"、反斜杠\\、换行\n与emoji🧪'.encode()
    editing = '11111111-1111-4111-8111-111111111111'
    submitted = '22222222-2222-4222-8222-222222222222'
    conversation = '33333333-3333-4333-8333-333333333333'
    request_id = '44444444-4444-4444-8444-444444444444'
    payload = {'enterpriseName': '合成恢复企业', 'contactName': '测试', 'contactPhone': '13800000000',
               'industry': '测试行业', 'scale': '50人以下', 'address': '合成地址', 'description': '草稿内容🧪'}
    enterprise_token, editing_token, park_token = (str(uuid.uuid4()) for _ in range(3))
    password = 'Restore1_' + secrets.token_urlsafe(24)
    password_hash = synthetic_password_hash(password)
    park_password = 'RestorePark_' + secrets.token_urlsafe(24)
    park_next_password = 'ChangedPark_' + secrets.token_urlsafe(24)
    park_password_hash = synthetic_password_hash(park_password)
    db.execute(f"""
INSERT INTO mv_enterprise_user(id,account,login_password,enterprise_name,enterprise_id,contact_name,phone,status,apply_id,enterprise_verified,verification_revision)
VALUES(901,'restore_verified','unusable-synthetic-hash','合成恢复企业',1,'测试','13800000000','active',1,1,2),
(902,'restore_editing','unusable-synthetic-hash','合成草稿企业',NULL,'测试','13800000000','active',NULL,0,0);
-- Keep the bootstrap required flag: restored legacy payload must not bypass it.
UPDATE mv_admin_user SET login_password={literal(park_password_hash)} WHERE id=6;
UPDATE mv_apply_record SET owner_user_id=901,enterprise_id=1,status='approved' WHERE id=1;
UPDATE mv_enterprise_user SET login_password={literal(password_hash)} WHERE id=901;
UPDATE mv_repair_order SET owner_user_id=901,enterprise_id=1,revision=7,status='completed',handler_name='合成处理人',progress=100,
 received_at=NOW(6)-INTERVAL 2 HOUR,first_processed_at=NOW(6)-INTERVAL 1 HOUR,completed_at=NOW(6) WHERE id=1;
INSERT INTO mv_repair_event(repair_id,revision,action,from_status,status,handler_name,progress,actor_name)
VALUES(1,7,'updated','pending','completed','合成处理人',100,'合成操作人');
UPDATE mv_feedback SET owner_user_id=901,enterprise_id=1,reply_content='独立回复🧪' WHERE id=(SELECT v.id FROM (SELECT id FROM mv_feedback ORDER BY id LIMIT 1) v);
INSERT INTO mv_apply_task(id,owner_user_id,status,revision,payload,apply_id,apply_no)
VALUES('{editing}',902,'editing',3,{literal(json.dumps(payload, ensure_ascii=False))},NULL,NULL),
('{submitted}',901,'submitted',5,{literal(json.dumps(payload, ensure_ascii=False))},1,(SELECT apply_no FROM mv_apply_record WHERE id=1));
INSERT INTO mv_apply_task_material(task_id,file_name,mime_type,size_bytes,content,category,recognition_status)
VALUES('{editing}','草稿原件.pdf','application/pdf',{len(pdf)},X'{pdf.hex()}','other','unsupported'),
('{submitted}','提交原件.pdf','application/pdf',{len(pdf)},X'{pdf.hex()}','other','unsupported');
INSERT INTO mv_apply_material(apply_id,owner_user_id,file_name,mime_type,size_bytes,content)
VALUES(1,901,'提交原件.pdf','application/pdf',{len(pdf)},X'{pdf.hex()}');
INSERT INTO mv_model_config(name,base_url,api_key,chat_model,enabled)
VALUES('synthetic-disabled','http://127.0.0.1:1/local-stub','','synthetic',0);
INSERT INTO mv_ai_conversation(session_id,owner_user_id,title,preview)
VALUES('{conversation}',901,'合成恢复会话','草稿卡片记录');
INSERT INTO mv_ai_chat_record(session_id,user_type,user_name,role,content,owner_user_id,external_session_id,event_type,event_id,event_payload)
VALUES('synthetic-internal','settlement','restore_verified','assistant','恢复测试🧪',901,'{conversation}','apply_task','{editing}',{literal(json.dumps({'taskId': editing}))});
INSERT INTO mv_knowledge_document(title,category,version,visibility,status,filename,file_size,original_file,chunk_count)
VALUES('合成恢复资料','test','v1','public','published','恢复资料.txt',{len(original)},X'{original.hex()}',1);
INSERT INTO mv_knowledge_chunk(document_id,ordinal,location,content)
VALUES(LAST_INSERT_ID(),0,'第1段','合成内容，未调用向量或模型');
INSERT INTO mv_enterprise_verification_audit(user_id,account,actor_id,actor_name,source,apply_id,action,before_enterprise_id,after_enterprise_id,before_verified,after_verified,evidence)
VALUES(901,'restore_verified',6,'合成管理员','apply',1,'verify',NULL,1,0,1,'自造恢复演练，不是实际核验');
INSERT INTO mv_repair_submission(user_type,user_id,request_id,request_hash,response_json)
VALUES('settlement',901,'{request_id}',REPEAT('a',64),'{{"synthetic":true}}');
INSERT INTO mv_notice_read_state(user_id,notice_id) VALUES(6,1);
UPDATE mv_id_generator SET value=GREATEST(value,902) WHERE name='enterprise_user';
UPDATE mv_id_generator SET value=9000 WHERE name='apply';
""", schema)
    for token, user_type, user_id, payload in [
        (enterprise_token, 'settlement', 901, {'account': 'restore_verified', 'enterpriseName': '合成恢复企业', 'enterpriseUserId': 901}),
        (editing_token, 'settlement', 902, {'account': 'restore_editing', 'enterpriseName': '合成草稿企业', 'enterpriseUserId': 902}),
        (park_token, 'park', 6, {'name': '合成恢复管理员', 'role': 'super', 'userId': 6}),
    ]:
        db.execute(f"INSERT INTO mv_session(token,user_type,user_id,payload,expires_at) VALUES({literal(token)},'{user_type}',{user_id},{literal(json.dumps(payload, ensure_ascii=False))},DATE_ADD(NOW(),INTERVAL 8 HOUR));", schema)
    private_json(private / 'restore-actors.json', {'verifiedToken': enterprise_token, 'editingToken': editing_token,
                 'verifiedPassword': password,
                 'parkToken': park_token, 'parkAccount': 'admin006', 'parkPassword': park_password,
                 'parkNextPassword': park_next_password, 'editingTask': editing, 'submittedTask': submitted,
                 'pdfSHA256': hashlib.sha256(pdf).hexdigest(), 'pdfSize': len(pdf)})
    return {'material': hashlib.sha256(pdf).hexdigest(), 'knowledge': hashlib.sha256(original).hexdigest()}


def validate_dump(path):
    text = path.read_text()
    if re.search(r'(?im)^\s*(?:USE\b|CREATE\s+DATABASE\b|DROP\s+DATABASE\b)', text):
        raise ValueError('Dump must not switch or create/drop a database')
    if re.search(r'(?i)(?:@@GLOBAL\.(?:GTID_PURGED|GTID_EXECUTED)|SQL_LOG_BIN)', text):
        raise ValueError('Dump must not copy GTID state or disable target binary logging')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source-config', required=True)
    parser.add_argument('--restore-config', required=True)
    parser.add_argument('--prefix', required=True)
    parser.add_argument('--output-dir', required=True)
    args = parser.parse_args()
    source_schema, restore_schema = (review_schema(args.prefix + suffix) for suffix in ('_source', '_restored'))
    output = output_directory(args.output_dir)
    source, target = ReviewDatabase(args.source_config), ReviewDatabase(args.restore_config)
    identities = [source.verify(), target.verify()]
    if identities[0]['uuid'] == identities[1]['uuid']:
        raise ValueError('Source and restore must be different disposable instances')
    checks = []

    def verify(name, condition):
        if not condition:
            raise AssertionError(name)
        checks.append(name)

    source.fresh_schema(source_schema)
    target.fresh_schema(restore_schema)
    bootstrap = (Path(__file__).resolve().parents[1] / 'sql/mysql_bootstrap.sql').read_text()
    source.execute(bootstrap, source_schema)  # Only the schema just created above.
    fixture_hashes = seed(source, source_schema, output)
    before = schema_snapshot(source, source_schema)
    verify('25 tables all populated with synthetic data', len(before) == 25 and all(row['rows'] > 0 for row in before.values()))
    dump = output / 'synthetic-backup.sql'
    source.dump(source_schema, dump)
    validate_dump(dump)
    verify('dump has no schema switch or GTID changes', True)
    # Target still must be empty immediately before import.
    verify('restore schema is empty', target.execute('SHOW TABLES;', restore_schema) == '')
    target.execute(dump.read_text(), restore_schema)
    after = schema_snapshot(target, restore_schema)
    verify('restored table set matches', set(before) == set(after))
    for table in before:
        for field in ('rows', 'dataSHA256', 'ddlSHA256'):
            verify(f'{table}: {field} matches', before[table][field] == after[table][field])
    for table, column, key in [('mv_apply_material', 'content', 'material'),
                               ('mv_apply_task_material', 'content', 'material'),
                               ('mv_knowledge_document', 'original_file', 'knowledge')]:
        hashes = target.execute(f'SELECT LOWER(SHA2({column},256)) FROM {table};', restore_schema).splitlines()
        verify(table + ': original bytes match fixture', bool(hashes) and all(value == fixture_hashes[key] for value in hashes))
    verify('source remains unchanged', schema_snapshot(source, source_schema) == before)
    verify('disabled synthetic model is preserved', target.execute('SELECT COUNT(*) FROM mv_model_config WHERE enabled=0 AND api_key=\'\';', restore_schema) == '1')
    report = {'source': {k: v for k, v in identities[0].items() if k != 'uuid'},
              'restore': {k: v for k, v in identities[1].items() if k != 'uuid'},
              'sourceSchema': source_schema, 'restoreSchema': restore_schema, 'differentInstances': True,
              'tables': after, 'fixtureSHA256': fixture_hashes, 'checks': checks, 'passed': len(checks),
              'dumpSHA256': hashlib.sha256(dump.read_bytes()).hexdigest(), 'realModelCalls': 0}
    (output / 'backup-restore-results.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'passed': len(checks), 'tableCount': len(after), 'versions': [i['version'] for i in identities]}))


if __name__ == '__main__':
    main()
