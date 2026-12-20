"""Points links at ported programs moved to examples/ports.

A link to examples/upstream/src/main/scala/<pkg>/<X>.scala whose file is now
examples/ports/src/main/scala/<pkg>/<X>.scala is rewritten, in docs/, the
README, and the example sources (fp's `mirrors`, header comments). Run with python3 -I from the repository root; then gen-book.py.
"""
import pathlib, re

root = pathlib.Path('.')
ports = root / 'examples/ports/src/main/scala'
pat = re.compile(r'examples/upstream/src/main/scala/([\w/]+\.scala)')

def fix(m):
    rel = m.group(1)
    old = root / 'examples/upstream/src/main/scala' / rel
    return f'examples/ports/src/main/scala/{rel}' if (ports / rel).is_file() and not old.is_file() else m.group(0)

files = [root / 'README.md', root / 'NOTICE.md', *root.glob('docs/*.md'), *root.glob('docs/manual/*.md'), *root.glob('docs/research/*.md'),
         *root.glob('examples/*/src/main/scala/**/*.scala'), *root.glob('examples/*/*.md')]
for f in files:
    s = f.read_text()
    t = pat.sub(fix, s)
    if t != s:
        f.write_text(t)
        print('relinked', f)
