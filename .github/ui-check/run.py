import glob, json, re, sys, time, traceback
from device import *

adb('root'); time.sleep(3); adb('wait-for-device')
print(sh('wm size'), sh('wm density'))
sh('wm size 1220x2712'); sh('wm density 440')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1')
sh('settings put secure immersive_mode_confirmations confirmed', check=False)
print(sh('cmd overlay list | grep -i cutout', check=False))
CUTOUT = 'com.android.internal.display.cutout.emulation'
print(sh(f'cmd overlay enable-exclusive --category {CUTOUT}.noCutout', check=False))
adb('install', '-r', glob.glob('app/build/outputs/apk/nonRoot_game/debug/*x86_64*.apk')[0])
sh(f'am start -W -n {PKG}/com.limelight.PcView', check=False); time.sleep(8)
stop_app()

fixture = json.load(open('.github/ui-check/sample_layout.json'))
write_prefs(f'{PKG}_preferences', {'checkbox_enable_keyboard': True, 'checkbox_remember_zoom_pan': True})
write_prefs('OSC_Keyboard', fixture['layout'])
write_prefs('specialPrefs', {'special_key': json.dumps(fixture['customKeys'])})

W, H = 2712, 1220
D = 440 / 160

def saved(key, name='OSC_Keyboard'):
    text = read_prefs(name)
    m = re.search(r'name="%s">([^<]*)<' % re.escape(key), text)
    return json.loads(m.group(1).replace('&quot;', '"')) if m else None

def menu(entry):
    sh('input keyevent 4'); time.sleep(1.2)
    return tap_on(entry, wait=1.5)

def step(name, action):
    print(f'-- {name}', flush=True)
    try:
        action()
    except Exception:
        traceback.print_exc()

def texts():
    return [n.get('text') or n.get('content-desc') for n in nodes() if n.get('text') or n.get('content-desc')]

start_stream()
print('screen', sh('wm size'), 'screenshot size', __import__('PIL.Image', fromlist=['Image']).open(__import__('io').BytesIO(adb('exec-out', 'screencap', '-p', binary=True))).size)
shot('01_stream')

def open_editor():
    sh('input keyevent 4'); time.sleep(1.2); shot('02_menu')
    tap_on('Edit layout', wait=1.5); shot('03_editor'); print(texts())
step('open', open_editor)

def size():
    tap(2571, 128); shot('04_selected')      # Enter key at the top right
    hit = find('Size'); print(hit and hit[3])
    bars = [n for n in nodes() if n.get('class') == 'android.widget.SeekBar']
    print([b.get('bounds') for b in bars])
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', bars[0].get('bounds')))
    swipe((x1 + x2) / 2 + 20, (y1 + y2) / 2, x2 - 60, (y1 + y2) / 2); shot('05_bigger'); print(saved('key_66'))
    tap_on('Exact values'); tap_on('Keep shape'); shot('06_size_details')
    bars = [n for n in nodes() if n.get('class') == 'android.widget.SeekBar']
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', bars[1].get('bounds')))
    swipe((x1 + x2) / 2 + 60, (y1 + y2) / 2, x1 + 120, (y1 + y2) / 2); shot('07_oval'); print(saved('key_66'))
    tap_on('Undo'); tap_on('Undo'); print('after undo', saved('key_66'))
    tap_on('Keep shape')
step('size', size)

def position():
    tap_on('Position'); shot('08_position_details')
    tap_on('Move left'); tap_on('Move down'); print(saved('key_66'))
    tap_on('Exact values'); shot('09_position')
    swipe(2571 - 60, 180, 1900, 620, 900); shot('10_moved'); print(saved('key_66'))
    sh('input swipe 1900 620 1500 620 3000 & sleep 1.6; screencap -p /sdcard/drag.png; wait')
    emit('11_dragging.png', adb('exec-out', 'cat /sdcard/drag.png', binary=True))
step('position', position)

def several():
    tap(700, 900); shot('12_nothing_selected')
    swipe(2250, 640, 2700, 1210, 800); shot('13_several'); print(texts())
    tap_on('Exact values'); shot('14_several_position')
    tap_on('Line up in a column'); tap_on('Space evenly down'); shot('15_lined_up')
    tap_on('Size'); shot('16_several_size'); tap_on('Same size'); shot('17_same_size')
step('several', several)

def dialogs():
    tap_on('Add or remove buttons', wait=1.5); shot('18_add'); print(texts()[:40])
    tap_on('Middle click'); tap_on('F5'); tap_on('OK', wait=1); shot('19_added')
    tap_on('More'); shot('20_more'); tap_on('Copy layout'); time.sleep(3)
    tap(700, 900); tap_on('Layout: all apps', exact=False); shot('21_choose_layout')
    tap_on('Its own layout', wait=1); shot('22_own_layout')
    tap_on('More'); tap_on('Remove all buttons'); shot('23_removed_all')
    tap_on('More'); tap_on('Paste layout', wait=1.5); shot('24_pasted')
    print(sh(f'ls -la /data/data/{PKG}/shared_prefs', check=False)); print(read_prefs('KeyboardAppLayouts')[:600])
step('dialogs', dialogs)

def typed():
    tap(2571, 128); tap_on('Size'); tap_on('Exact values')
    values = [n for n in nodes() if (n.get('text') or '').endswith('×')]
    print([v.get('text') for v in values])
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', values[0].get('bounds')))
    tap((x1 + x2) / 2, (y1 + y2) / 2, 1.5); shot('25_typing')
    sh('input text 2'); sh('input keyevent 66'); time.sleep(1); shot('26_typed')
step('typed', typed)

def close():
    sh('input keyevent 4'); time.sleep(1); shot('27_closed')
step('close', close)

def zoom_key():
    layout = saved('custom_zoom1', 'OSC_Keyboard_app_0_1') or saved('custom_zoom1'); print(layout)
    x, y = layout['LEFT'] + layout['WIDTH'] / 2, layout['TOP'] + layout['HEIGHT'] / 2
    hold(x, y, 1200); shot('28_zoom_key_held'); tap(x, y, 1); shot('29_zoom_saved'); tap(x, y, 1); shot('30_zoom_off')
step('zoom key', zoom_key)

def import_file():
    menu('Edit layout'); tap_on('More'); tap_on('Import from a file', wait=1); shot('31_import')
    tap_on('OK', wait=4); shot('32_picker'); sh('input keyevent 4'); time.sleep(5); shot('33_back')
    print(sh('dumpsys activity activities | grep -E "ResumedActivity|Hist "', check=False))
step('import', import_file)

def restart():
    stop_app(); start_stream(); shot('34_restarted')
step('restart', restart)

def other_screen():
    stop_app(); sh('wm size 1080x1920'); sh('wm density 420'); time.sleep(3)
    start_stream(); shot('35_other_screen')
step('other screen', other_screen)
crashes()
