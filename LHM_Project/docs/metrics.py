#!/usr/bin/env python3
"""Approximate code metrics for the LHM project (run from the project folder: python3 docs/metrics.py).
Counts, per package: files, lines of code (non-blank, non-comment), comment lines, methods and constructors,
and decision points (if, for, while, case, catch, &&, ||, ?). Regex based, so the figures are approximate.
Cyclomatic complexity of a method is approximately 1 + its decision points."""
import glob, json, re, os
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
decision = re.compile(r'\b(if|for|while|case|catch)\b|&&|\|\||\?')
method_re = re.compile(r'(public|private|protected|static|abstract|final|\s)*[\w<>\[\],\s]+\s+\w+\s*\([^;]*\)\s*(throws [\w, ]+)?\{')
def scan(files):
    loc = com = meth = dp = 0
    for f in files:
        in_comment = False
        for line in open(f):
            s = line.strip()
            if not s:
                continue
            if in_comment:
                com += 1
                in_comment = '*/' not in s
                continue
            if s.startswith('/*'):
                com += 1
                in_comment = '*/' not in s
                continue
            if s.startswith('//'):
                com += 1
                continue
            loc += 1
            if method_re.match(s) and not re.match(r'(if|for|while|switch|catch|else|return|new)\b', s) and 'class ' not in s:
                meth += 1
            dp += len(decision.findall(s))
    return dict(files=len(files), loc=loc, comments=com, methods=meth, decisions=dp)
result = {}
for pkg in ['model', 'ocl', 'service', 'app']:
    result[pkg] = scan(glob.glob(f'{root}/src/lhm/{pkg}/*.java'))
result['tests'] = scan(glob.glob(f'{root}/test/lhm/*/*.java'))
prod = {k: sum(result[p][k] for p in ['model', 'ocl', 'service', 'app']) for k in ['files', 'loc', 'comments', 'methods', 'decisions']}
result['production'] = prod
result['money_files_double'] = sum(1 for f in glob.glob(f'{root}/src/lhm/*/*.java') if re.search(r'\bdouble\b', open(f).read()))
result['money_test_files_double'] = sum(1 for f in glob.glob(f'{root}/test/lhm/*/*.java') if re.search(r'\bdouble\b|\b\d+\.\d+\b', open(f).read()))
for name in ['model', 'ocl', 'service', 'app', 'tests', 'production']:
    r = result[name]
    print(f"{name:11s} files={r['files']:3d} loc={r['loc']:5d} comments={r['comments']:4d} methods={r['methods']:4d} decisions={r['decisions']:4d}")
print('files using double:', result['money_files_double'], ' test files with decimal literals:', result['money_test_files_double'])
json.dump(result, open(f'{root}/docs/metrics.json', 'w'), indent=1)
