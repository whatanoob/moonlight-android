"""Small helpers to drive the emulator and to get screenshots out through the job log."""
import base64, io, re, subprocess, time
import xml.etree.ElementTree as ET
from PIL import Image

PKG = 'io.github.whatanoob.artevibe.debug'

def adb(*args, check=True, binary=False):
    r = subprocess.run(['adb', *args], capture_output=True)
    if check and r.returncode:
        raise RuntimeError(f'adb {args}: {r.stdout.decode()} {r.stderr.decode()}')
    return r.stdout if binary else r.stdout.decode(errors='replace')

def sh(cmd, check=True):
    return adb('shell', cmd, check=check)

def emit(name, data):
    print(f'@@FILE {name}')
    text = base64.b64encode(data).decode()
    for i in range(0, len(text), 2000):
        print('@@' + text[i:i + 2000])
    print('@@END', flush=True)

def shot(name, width=1500):
    img = Image.open(io.BytesIO(adb('exec-out', 'screencap', '-p', binary=True))).convert('RGB')
    img = img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)
    out = io.BytesIO()
    img.save(out, 'JPEG', quality=82)
    emit(name + '.jpg', out.getvalue())

def nodes():
    for _ in range(4):
        sh('uiautomator dump /sdcard/ui.xml', check=False)
        try:
            return list(ET.fromstring(sh('cat /sdcard/ui.xml')).iter('node'))
        except Exception:
            time.sleep(1)
    return []

def find(text, all_nodes=None, exact=True):
    for n in all_nodes or nodes():
        for v in (n.get('text'), n.get('content-desc')):
            if v and (v == text if exact else text.lower() in v.lower()):
                x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', n.get('bounds')))
                return n, (x1 + x2) // 2, (y1 + y2) // 2, (x1, y1, x2, y2)
    return None

def tap(x, y, wait=0.6):
    sh(f'input tap {int(x)} {int(y)}'); time.sleep(wait)

def swipe(x1, y1, x2, y2, ms=600, wait=0.6):
    sh(f'input swipe {int(x1)} {int(y1)} {int(x2)} {int(y2)} {ms}'); time.sleep(wait)

def hold(x, y, ms=900, wait=0.6):
    swipe(x, y, x, y, ms, wait)

def tap_on(text, exact=True, wait=0.8):
    hit = find(text, exact=exact)
    if not hit:
        print(f'!! not found: {text!r}; visible: ' + str([n.get('text') or n.get('content-desc') for n in nodes() if n.get('text') or n.get('content-desc')][:60]))
        return False
    tap(hit[1], hit[2], wait)
    return True

def write_prefs(name, values):
    """values: {key: bool | int | float | str}"""
    from xml.sax.saxutils import escape, quoteattr
    rows = []
    for k, v in values.items():
        if isinstance(v, bool): rows.append(f'<boolean name={quoteattr(k)} value="{str(v).lower()}" />')
        elif isinstance(v, int): rows.append(f'<int name={quoteattr(k)} value="{v}" />')
        elif isinstance(v, float): rows.append(f'<float name={quoteattr(k)} value="{v}" />')
        else: rows.append(f'<string name={quoteattr(k)}>{escape(v)}</string>')
    open('/tmp/prefs.xml', 'w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + '\n'.join(rows) + '\n</map>\n')
    adb('push', '/tmp/prefs.xml', '/data/local/tmp/prefs.xml')
    d = f'/data/data/{PKG}/shared_prefs'
    sh(f'mkdir -p {d} && cp /data/local/tmp/prefs.xml {d}/{name}.xml && U=$(stat -c %u /data/data/{PKG}) && chown $U:$U {d} {d}/{name}.xml && chmod 771 {d} && chmod 660 {d}/{name}.xml && restorecon -R {d}')

def read_prefs(name):
    return sh(f'cat /data/data/{PKG}/shared_prefs/{name}.xml', check=False)

def start_stream(wait=6, app=1):
    sh(f'am start -W -n {PKG}/com.limelight.Game --es Host 10.0.2.2 --ei Port 47989 --ei HttpsPort 47984 '
       f'--es AppName Preview --ei AppId {app} --es UniqueId 0123456789ABCDEF --es UUID 0 --es PcName Desk')
    time.sleep(wait)

def stop_app():
    sh(f'am force-stop {PKG}'); time.sleep(1)

def crashes():
    log = adb('logcat', '-d', '-b', 'crash', check=False)
    ours = [part for part in log.split('FATAL EXCEPTION') if PKG in part]
    print('== crash log ==\n' + ('\n'.join(part[:6000] for part in ours) or 'none'))
