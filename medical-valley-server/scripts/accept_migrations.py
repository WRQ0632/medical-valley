#!/usr/bin/env python3
"""Migration regression on a verified disposable native MySQL instance, using synthetic data only.

Creates fresh schemas, never imports a backup, never starts an application or calls AI.
Schemas remain for inspection; destroy the disposable instance after acceptance.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess

SQL = Path(__file__).resolve().parents[1] / 'sql'
MIGRATIONS = [
    'repair_enterprise_name', 'id_generator', 'session', 'enterprise_isolation_schema',
    'settlement_ownership', 'enterprise_verification', 'knowledge', 'ai',
    'ai_conversation', 'repair_workflow', 'feedback_reply', 'notice_read_state',
    'apply_material', 'apply_task', 'apply_record_profile', 'interface_copy', 'repair_history',
    'password_change_required',
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mysql', default='/usr/local/mysql/bin/mysql')
    parser.add_argument('--socket', required=True)
    parser.add_argument('--expected-datadir', required=True)
    parser.add_argument('--port', required=True, type=int)
    parser.add_argument('--prefix', required=True)
    parser.add_argument('--output-dir', required=True)
    args = parser.parse_args()
    socket, datadir = Path(args.socket).resolve(), Path(args.expected_datadir).resolve()
    if (not 1024 <= args.port <= 65535 or args.port == 3306
            or not re.fullmatch(r'medical_valley_review_[a-z0-9_]{1,20}', args.prefix)
            or not datadir.is_relative_to(Path('/private/tmp'))
            or socket.parent != datadir.parent or not socket.is_socket()):
        parser.error('Require a disposable /private/tmp datadir, sibling socket, independent port and review schema prefix')
    client = [args.mysql, '--no-defaults', '--protocol=SOCKET', '--socket=' + str(socket),
              '--user=root', '--batch', '--skip-column-names', '--default-character-set=utf8mb4']

    def query(sql, schema=None):
        result = subprocess.run(client + (['--database=' + schema] if schema else []),
                                input=sql, text=True, capture_output=True)
        if result.returncode:
            raise RuntimeError(result.stderr.strip())
        return result.stdout.strip()

    version, port, actual_dir, actual_socket = query('SELECT @@version,@@port,@@datadir,@@socket;').split('\t')
    if int(port) != args.port or Path(actual_dir).resolve() != datadir or Path(actual_socket).resolve() != socket:
        parser.error('Actual MySQL identity differs from explicitly verified target')
    output = Path(args.output_dir)
    output.mkdir(parents=True, exist_ok=True)
    checks = []

    def verify(name, condition):
        if not condition:
            raise AssertionError(name)
        checks.append(name)

    def run_migrations(schema):
        for name in MIGRATIONS:
            source = (SQL / ('migration_' + name + '.sql')).read_text()
            # Run repository SQL unchanged. A hardcoded USE must fail this regression.
            query(source, schema)
            verify(schema + ': ' + name + ' completed', True)

    def columns(schema, table):
        return query(f"SELECT column_name FROM information_schema.columns WHERE table_schema='{schema}' "
                     f"AND table_name='{table}' ORDER BY ordinal_position;").splitlines()

    def snapshot(schema, original_columns=None):
        tables = query('SHOW TABLES;', schema).splitlines()
        original_columns = original_columns or {table: columns(schema, table) for table in tables}
        rows = {}
        for table, fields in original_columns.items():
            expression = ','.join("'" + field + "',`" + field + '`' for field in fields)
            rows[table] = sorted(query(f'SELECT JSON_OBJECT({expression}) FROM `{table}`;', schema).splitlines())
        return original_columns, rows

    def schema_shape(schema):
        # Column order, index names and auto_increment counters do not alter mapper compatibility.
        cols = query("SELECT table_name,column_name,column_type,is_nullable,COALESCE(column_default,'<NULL>'),"
                     "extra,COALESCE(collation_name,'') FROM information_schema.columns "
                     f"WHERE table_schema='{schema}' ORDER BY table_name,column_name;")
        indexes = query("SELECT table_name,non_unique,index_type,GROUP_CONCAT(column_name ORDER BY seq_in_index) "
                        f"FROM information_schema.statistics WHERE table_schema='{schema}' "
                        "GROUP BY table_name,index_name,non_unique,index_type ORDER BY 1,2,3,4;")
        fks = query("SELECT table_name,column_name,referenced_table_name,referenced_column_name "
                    f"FROM information_schema.key_column_usage WHERE table_schema='{schema}' "
                    "AND referenced_table_name IS NOT NULL ORDER BY 1,2;")
        return cols, indexes, fks

    # CREATE without IF NOT EXISTS deliberately refuses to touch a prior run's schema.
    schemas = [args.prefix + suffix for suffix in ('_expected', '_legacy', '_partial')]
    for schema in schemas:
        verify('fresh schema ' + schema, query(f"SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='{schema}';") == '0')
    expected, legacy, partial = schemas
    bootstrap = (SQL / 'mysql_bootstrap.sql').read_text()
    ddl = '\n'.join(re.findall(r'CREATE TABLE (?:IF NOT EXISTS )?\w+ \(.*?\) ENGINE=.*?;', bootstrap, re.S))
    fixture = (Path(__file__).parent / 'fixtures/legacy_schema.sql').read_text()
    for schema in schemas:
        query(f'CREATE DATABASE `{schema}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;')
        query(ddl if schema == expected else fixture, schema)

    seed = """
INSERT INTO mv_enterprise VALUES (701,'Synthetic same name','test','small',1,'test','13800000000','active','2020-01-01','2020-01-01','2020-01-01');
INSERT INTO mv_admin_user(id,account,login_password,name,role_code,department,phone,status,created_at,updated_at)
VALUES(702,'synthetic_admin','not-a-usable-password','test','super','test','13800000000','active','2020-01-01','2020-01-01');
INSERT INTO mv_enterprise_user(id,account,login_password,enterprise_name,contact_name,phone,status,created_at,updated_at)
VALUES(703,'synthetic_user','not-a-usable-password','Synthetic same name','test','13800000000','active','2020-01-01','2020-01-01');
INSERT INTO mv_apply_record(id,apply_no,enterprise_name,contact_name,contact_phone,apply_date,status,created_at,updated_at)
VALUES(704,'SYNTHETIC-704','Synthetic same name','test','13800000000','2020-01-01','approved','2020-01-02','2020-01-03');
INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,created_at,updated_at)
VALUES(705,'SYNTHETIC-705','water','Original repair','test','13800000000','2020-01-01','completed','2020-01-01','2020-01-01');
INSERT INTO mv_feedback(id,user_name,feedback_type,content,submit_time,status,process_time,created_at,updated_at)
VALUES('FB20200017','Synthetic same name','facility','Original feedback','2020-01-01','processed',5,'2020-01-01','2020-01-01');
INSERT INTO mv_notice(id,title,notice_type,content,status,publish_time,publish_date,publisher,created_at,updated_at)
VALUES(706,'Original notice','park','Original body','published','2020-01-01','2020-01-01','test','2020-01-01','2020-01-01');
INSERT INTO mv_dict(type,code,label,sort_order) VALUES('repair_type','water','水管维修',1),('feedback_type','facility','Custom label',2);
"""
    for schema in (legacy, partial):
        query(seed, schema)
        if schema == partial:
            # Simulate partial manual DDL, saved values, and an equivalent differently named index.
            query("ALTER TABLE mv_repair_order ADD enterprise_name VARCHAR(128) NULL;"
                  "ALTER TABLE mv_apply_record ADD owner_user_id BIGINT NULL;"
                  "ALTER TABLE mv_feedback ADD owner_user_id BIGINT NULL;"
                  "ALTER TABLE mv_repair_order ADD owner_user_id BIGINT NULL;"
                  "ALTER TABLE mv_enterprise_user ADD enterprise_id BIGINT NULL;"
                  "UPDATE mv_enterprise_user SET enterprise_id=701,updated_at='2020-01-01';"
                  "UPDATE mv_apply_record SET owner_user_id=703,updated_at='2020-01-03';"
                  "CREATE INDEX synthetic_existing_owner ON mv_repair_order(owner_user_id);"
                  "ALTER TABLE mv_apply_record ADD submit_time DATETIME NULL;"
                  "UPDATE mv_apply_record SET submit_time='2019-12-31',updated_at='2020-01-03';", schema)
        original, before = snapshot(schema)
        # The copy migration intentionally normalizes only agreed old labels.
        before['mv_dict'] = [row.replace('水管维修', '水电维修') for row in before['mv_dict']]
        run_migrations(schema)
        verify(schema + ': all original rows and fields retained', snapshot(schema, original)[1] == before)
        verify(schema + ': matches bootstrap columns/indexes/foreign keys', schema_shape(schema) == schema_shape(expected))
        verify(schema + ': no name-based ownership or verification backfill',
               query(f"SELECT {'enterprise_id=701' if schema == partial else 'enterprise_id IS NULL'} AND enterprise_verified=0 AND verification_revision=0 FROM mv_enterprise_user;", schema) == '1'
               and query(f"SELECT enterprise_id IS NULL AND {'owner_user_id=703' if schema == partial else 'owner_user_id IS NULL'} FROM mv_apply_record;", schema) == '1')
        verify(schema + ': feedback is preserved without invented reply', query("SELECT content='Original feedback' AND reply_content IS NULL FROM mv_feedback;", schema) == '1')
        verify(schema + ': submit time backfill or existing value retained', query('SELECT submit_time FROM mv_apply_record;', schema)
               == ('2019-12-31 00:00:00' if schema == partial else '2020-01-02 00:00:00'))
        verify(schema + ': historical repair times remain unknown', query(
            'SELECT received_at IS NULL AND first_processed_at IS NULL AND completed_at IS NULL FROM mv_repair_order;', schema) == '1')
        query("UPDATE mv_repair_order SET received_at='2026-10-21 10:00:00',first_processed_at='2026-10-21 10:05:00',completed_at='2026-10-21 10:30:00' WHERE id=705;"
              "INSERT INTO mv_repair_event(repair_id,revision,action,status,progress) VALUES(705,0,'updated','completed',100);", schema)
        # Existing generator high watermarks and post-upgrade content must survive replay.
        query("UPDATE mv_id_generator SET value=9000 WHERE name='apply';"
              "INSERT INTO mv_ai_chat_record(session_id,user_type,user_name,role,content) VALUES('synthetic','settlement','test','user','Original chat');"
              "INSERT INTO mv_apply_material(apply_id,owner_user_id,file_name,mime_type,size_bytes,content) VALUES(704,703,'synthetic.pdf','application/pdf',4,0x25504446);", schema)
        _, after = snapshot(schema)
        shape = schema_shape(schema)
        run_migrations(schema)
        verify(schema + ': replay preserves all data including files/chat/generators', snapshot(schema)[1] == after)
        verify(schema + ': replay preserves structure', schema_shape(schema) == shape)
        verify(schema + ': generator never decreases', query("SELECT value FROM mv_id_generator WHERE name='apply';", schema) == '9000')

    # New lifecycle columns are structural only: never infer a legacy account's password state.
    for schema in (legacy, partial):
        verify(schema + ': legacy accounts are not automatically marked',
               query('SELECT password_change_required FROM mv_enterprise_user;', schema) == '0')
    lifecycle = (SQL / 'migration_password_change_required.sql').read_text()
    for table in ('mv_admin_user', 'mv_enterprise_user'):
        query(f"ALTER TABLE {table} MODIFY password_change_required VARCHAR(10) NOT NULL DEFAULT '0';", expected)
        try:
            query(lifecycle, expected)
        except RuntimeError:
            verify(table + ': incompatible lifecycle column rejected', True)
        else:
            raise AssertionError('Incompatible lifecycle column accepted')
        query(f'ALTER TABLE {table} MODIFY password_change_required TINYINT(1) NOT NULL DEFAULT 0;', expected)
        query(lifecycle, expected)
        verify(table + ': lifecycle migration recovers after failed definition check', True)

    report = {'version': version, 'port': args.port, 'schemas': schemas, 'checks': checks,
              'passed': len(checks), 'modelCalls': 0, 'businessDatabaseAccess': False}
    (output / 'migration-results.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'passed': len(checks), 'version': version, 'schemas': schemas}))


if __name__ == '__main__':
    main()
