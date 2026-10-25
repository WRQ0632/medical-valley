#!/usr/bin/env python3
"""Reject missing or skipped database gates without printing Surefire environment properties."""
import argparse
import json
from pathlib import Path
import xml.etree.ElementTree as ET

DATABASE_CLASSES = {
    'ServerPaginationIntegrationTest', 'SettlementIsolationTest', 'RepairSubmissionIntegrationTest',
    'EnterpriseVerificationTest', 'ApplyTaskIntegrationTest', 'ContractStatsIsolationTest',
    'ReviewRegressionIntegrationTest', 'RepairHistoryIntegrationTest', 'PasswordLifecycleIntegrationTest',
}


def summarize(directory):
    counts = {name: 0 for name in ('tests', 'failures', 'errors', 'skipped')}
    found = set()
    for path in Path(directory).glob('TEST-*.xml'):
        suite = ET.parse(path).getroot()
        for name in counts:
            counts[name] += int(suite.get(name, '0'))
        name = suite.get('name', '').rsplit('.', 1)[-1]
        if name in DATABASE_CLASSES and int(suite.get('tests', '0')) > 0:
            found.add(name)
    if found != DATABASE_CLASSES or counts['tests'] == 0 or any(counts[k] for k in ('failures', 'errors', 'skipped')):
        raise ValueError('Missing database regression classes, skipped tests, or failed tests')
    return counts


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory')
    args = parser.parse_args()
    print(json.dumps(summarize(args.directory)))
