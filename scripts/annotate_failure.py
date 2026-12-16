import pathlib
import sys
p = pathlib.Path(sys.argv[1])
if p.exists():
    text = p.read_text(errors='replace')[-50000:]
    print('::error::' + text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'))
