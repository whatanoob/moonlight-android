import glob, io, json, re, time, traceback
from PIL import Image
from device import *

adb('root'); time.sleep(3); adb('wait-for-device')
# The emulator is slow enough for other apps to stop responding
sh('settings put global hide_error_dialogs 1')
if find('Wait'): tap_on('Wait')
sh('wm size 1220x2712'); sh('wm density 440')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1')
sh('settings put secure immersive_mode_confirmations confirmed', check=False)
adb('install', '-r', glob.glob('app/build/outputs/apk/nonRoot_game/debug/*x86_64*.apk')[0])
sh(f'am start -W -n {PKG}/com.limelight.PcView', check=False); time.sleep(8)
stop_app()

fixture = json.load(open('.github/ui-check/sample_layout.json'))
DEFAULTS = {'checkbox_enable_keyboard': True, 'checkbox_remember_zoom_pan': True}

def reset(defaults=DEFAULTS, layout=fixture['layout']):
    stop_app()
    sh(f'rm -f /data/data/{PKG}/shared_prefs/*.xml')
    write_prefs('_has_set_default_values', {'_has_set_default_values': True})
    write_prefs(f'{PKG}_preferences', defaults)
    write_prefs('OSC_Keyboard', layout)
    write_prefs('specialPrefs', {'special_key': json.dumps(fixture['customKeys'])})

def saved(key, name='OSC_Keyboard'):
    m = re.search(r'name="%s">([^<]*)<' % re.escape(key), read_prefs(name))
    return json.loads(m.group(1).replace('&quot;', '"')) if m else None

def center(key, name='OSC_Keyboard'):
    b = saved(key, name)
    return b['LEFT'] + b['WIDTH'] / 2, b['TOP'] + b['HEIGHT'] / 2

def texts():
    return [n.get('text') or n.get('content-desc') for n in nodes() if n.get('text') or n.get('content-desc')]

def open_editor():
    sh('input keyevent 4'); time.sleep(1.2); tap_on('Controls')
    return tap_on('Edit layout', wait=1.5)

def expect(what, actual, wanted):
    print(('PASS ' if actual == wanted else 'FAIL ') + what + ('' if actual == wanted else f': {actual!r} instead of {wanted!r}'), flush=True)

def near(what, actual, wanted, tolerance=3):
    ok = all(abs(a - b) <= tolerance for a, b in zip(actual, wanted))
    print(('PASS ' if ok else 'FAIL ') + what + f' ({actual} ~ {wanted})', flush=True)

def shot_while_dragging(name, x1, y1, x2, y2):
    # The finger arrives after 1 second and then stays there
    script = f'input motionevent DOWN {x1:.0f} {y1:.0f}; ' + ''.join(
        f'input motionevent MOVE {x1 + (x2 - x1) * i / 12:.0f} {y1 + (y2 - y1) * i / 12:.0f}; ' for i in range(1, 13))
    sh(script); shot(name); sh(f'input motionevent UP {x2:.0f} {y2:.0f}'); time.sleep(0.6)

def step(action):
    print(f'-- {action.__name__}', flush=True)
    try:
        action()
    except Exception:
        traceback.print_exc()
        shot('error_' + action.__name__)
    return action

@step
def menu_pages():
    reset(); start_stream()
    sh('input keyevent 4'); time.sleep(1.2); shot('m1_stream'); print(texts())
    tap_on('Performance overlay'); shot('m2_overlay_on')
    tap_on('Controls'); shot('m3_controls'); print(texts())
    tap_on('Special keys'); tap_on('On-screen controller'); shot('m4_toggled')
    tap_on('Special keys'); tap_on('On-screen controller')
    tap_on('Mouse'); shot('m5_mouse'); tap_on('Absolute touch'); shot('m6_mouse_changed')
    tap_on('Keys'); shot('m7_keys'); print(texts())
    tap_on('PC'); shot('m8_pc')
    tap(2300, 600, 1); expect('tapping outside closes the menu', texts(), [])
    sh('input keyevent 4'); time.sleep(1); expect('opens on the last page', 'Upload Clipboard' in texts(), True)
    sh('input keyevent 4'); time.sleep(1); expect('back closes the menu', texts(), [])

@step
def menu_with_a_controller():
    sh('input keyevent 4'); time.sleep(1)
    for key in ('DPAD_DOWN', 'DPAD_UP', 'DPAD_UP'): sh(f'input gamepad keyevent {key}'); time.sleep(0.3)
    shot('m9_focus')
    for key in ('DPAD_UP', 'DPAD_UP', 'DPAD_RIGHT', 'DPAD_DOWN'): sh(f'input gamepad keyevent {key}'); time.sleep(0.3)
    shot('m10_focus_moved'); sh('input gamepad keyevent BUTTON_A'); time.sleep(1); shot('m11_pressed')
    print(texts()); sh('input keyevent 4'); time.sleep(1)

@step
def quitting():
    reset(); start_stream(); sh('input keyevent 4'); time.sleep(1); tap_on('Stream'); tap_on('Quit Session', wait=1.5); shot('m12_quit'); tap_on('No')

@step
def selecting():
    reset(); start_stream()
    print([n.get('bounds') for n in nodes() if n.get('resource-id') == 'android:id/content'])
    open_editor(); shot('01_open')
    tap(*center('key_61')); expect('tapped button is selected', 'Tab' in texts(), True)
    tap_on('Exact values')
    value = [n for n in nodes() if (n.get('text') or '').endswith('×')][0]
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', value.get('bounds')))
    tap((x1 + x2) / 2, (y1 + y2) / 2, 1.5); shot('02_typing')
    sh('input text 1.5'); sh('input keyevent 66'); time.sleep(1)
    b = saved('key_61'); expect('typed size', (b['SCALE_X'], b['SCALE_Y']), (1.5, 1.5))
    near('resized around its center', center('key_61'), (2571, 743), 30)
    tap_on('Exact values')

@step
def resizing_with_the_corner():
    b = saved('key_61'); left, bottom = b['LEFT'] - 14, b['TOP'] - 14
    swipe(left, bottom, left - 100, bottom - 100, 900); shot('03_corner'); b = saved('key_61'); print(b)
    expect('corner keeps the shape', b['SCALE_X'] == b['SCALE_Y'] > 2, True)
    tap_on('Undo'); expect('undone', saved('key_61')['SCALE_X'], 1.5)
    tap_on('Redo'); expect('redone', saved('key_61')['SCALE_X'], b['SCALE_X'])
    tap_on('Undo'); tap_on('Undo'); expect('back to the start', saved('key_61')['WIDTH'], 154); shot('04_undone')

@step
def moving_from_empty_space():
    tap(*center('key_8')); x, y = center('key_8')
    swipe(900, 900, 1200, 900, 900); near('moved by the distance of the finger', center('key_8'), (x + 300 - 20, y), 45)
    shot('05_moved'); tap_on('Undo')

@step
def holding_selects_several():
    tap(*center('key_8')); hold(*center('m_3')); shot('06_two_selected'); expect('two are selected', '2 buttons' in texts(), True)
    x, y = center('key_8'); shot_while_dragging('07_dragging_two', x, y, x + 500, y - 300)
    a, b = center('key_8'), center('m_3'); near('they move together', (b[0] - a[0], b[1] - a[1]), (0, 260), 2)
    tap_on('Undo')

@step
def helpers_while_dragging():
    x, y = center('key_10'); tap(x, y); shot_while_dragging('07a_below_toolbar', x, y, x + 100, 180); tap_on('Undo')
    x2, y2 = center('key_8'); shot_while_dragging('07b_guides', x, y, x + 300, y2 + 25); near('in a row with the other button', center('key_10')[1:], (y2,), 1); tap_on('Undo')

@step
def toolbar_moves():
    x, y = find('Undo')[1:3]; swipe(x - 110, y, 300, 700, 900); shot('08_toolbar_moved')
    moved = find('Undo')[1:3]; expect('toolbar was dragged', moved != (x, y), True)
    swipe(moved[0] - 110, moved[1], 2600, 1210, 900); shot('09_toolbar_in_the_corner'); print(find('Done')[3])
    tap(1400, 200); moved = find('Undo')[1:3]; swipe(moved[0] - 110, moved[1], x - 110, y, 900)

@step
def adding():
    tap_on('Add or remove buttons', wait=1.5)
    for name in ('Stick', 'D-pad', 'Touchpad (left drag)', 'Right click'):
        tap_on(name, wait=0.3)
    shot('10_add'); tap_on('OK', wait=1); shot('11_added'); print(texts())
    expect('right click was removed', saved('m_3')['HIDDEN'], True)
    expect('new ones have the default size', [saved(k)['SCALE_X'] for k in ('rocker_1', 'dpad_1', 'm_11')], [1, 1, 1])
    tap_on('Undo'); expect('one step to undo', (saved('m_3')['HIDDEN'], saved('rocker_1')['HIDDEN']), (False, True))

@step
def flat_button():
    tap(*center('key_66')); tap_on('Exact values'); tap_on('Keep shape')
    bar = [n for n in nodes() if n.get('class') == 'android.widget.SeekBar'][1]
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', bar.get('bounds')))
    swipe((x1 + x2) / 2 + 20, (y1 + y2) / 2, x1 + 90, (y1 + y2) / 2); shot('12_flat'); print(saved('key_66'))
    tap_on('Undo'); tap_on('Keep shape'); tap_on('Exact values')

@step
def copying_to_an_own_layout():
    tap_on('More'); tap_on('Copy layout'); time.sleep(3)
    tap(1356, 1000); tap_on('Layout: all apps', exact=False, wait=1); shot('13_choose_layout'); tap_on('Its own layout', wait=1)
    own = 'OSC_Keyboard_app_0_1'
    tap_on('More'); tap_on('Remove all buttons'); expect('all are gone', saved('key_66', own)['HIDDEN'], True)
    expect('shared layout is unchanged', saved('key_66')['HIDDEN'], False)
    tap_on('More'); tap_on('Paste layout', wait=1.5); shot('14_pasted')
    near('pasted at the same place', (saved('key_66', own)['X'], saved('key_66', own)['Y']), (saved('key_66')['X'], saved('key_66')['Y']), 0.0001)
    tap_on('Undo'); shot('15_paste_undone'); tap_on('Redo'); tap_on('More'); tap_on('Restore the original layout', wait=1.5); shot('16_original'); tap_on('Undo', wait=1)
    tap_on('Done'); shot('17_done')
    before = saved('key_66', own); open_editor(); tap(*center('key_66', own)); tap_on('Remove'); tap_on('Done'); expect('removed', saved('key_66', own)['HIDDEN'], True)
    open_editor(); tap_on('Undo'); tap_on('Done'); expect('can be undone after opening the editor again', saved('key_66', own), before)

@step
def zoom_key():
    x, y = center('custom_zoom1'); hold(x, y, 1300); shot('18_zoom_key_held'); tap(x, y, 1); shot('19_zoom_saved'); tap(x, y, 1); shot('20_zoom_off'); tap(x, y, 1)
    open_editor(); shot('21_editing_zoomed'); sh('input keyevent 4'); time.sleep(1); tap(x, y, 1)

@step
def importing_a_file():
    file = {'layoutVersion': 2, 'buttons': {'key_66': {'X': 0.5, 'Y': 0.5, 'SCALE_X': 2, 'SCALE_Y': 2}, 'custom_new': {'X': 0.25, 'Y': 0.5}},
            'customKeys': [{'id': 'new', 'name': 'New', 'keys': ['0x41']}]}
    open('/tmp/shared_layout.json', 'w').write(json.dumps(file)); adb('push', '/tmp/shared_layout.json', '/sdcard/Download/shared_layout.json')
    print(sh('content call --uri content://media --method scan_file --arg /storage/emulated/0/Download/shared_layout.json', check=False)); time.sleep(2)
    open_editor(); tap_on('More'); tap_on('Import from a file', wait=1); tap_on('OK', wait=4)
    if not find('shared_layout.json'):
        tap_on('Show roots', wait=1.5); tap_on('Downloads', wait=2)
    if not tap_on('shared_layout.json', wait=7): shot('22_picker')
    shot('23_imported'); print(sh('dumpsys activity activities | grep -E "ResumedActivity|Hist "', check=False))
    print(read_prefs('OSC_Keyboard_app_0_1')[:700])

@step
def portrait():
    reset(); start_stream(); open_editor(); tap(*center('key_61')); tap_on('Position'); tap_on('Move left'); tap_on('Undo'); tap_on('Done')
    sh('input keyevent 4'); time.sleep(1.2); tap_on('Stream'); tap_on('Rotate Screen', wait=4); shot('24_rotated')
    sh('input keyevent 4'); time.sleep(1.2); shot('m13_menu_rotated'); sh('input keyevent 4'); time.sleep(1)
    open_editor(); time.sleep(1); shot('24a_editing_rotated'); tap_on('Done')
    sh('input keyevent 4'); time.sleep(1.2); tap_on('Stream'); tap_on('Rotate Screen', wait=4); shot('24b_rotated_back')

@step
def gear_setting():
    reset({**DEFAULTS, 'checkbox_show_layout_gear': True, 'checkbox_enable_analog_stick_new': True}, {**fixture['layout'], 'rocker_1': json.dumps({'X': 0.25, 'Y': 0.6, 'SCALE_X': 1, 'SCALE_Y': 1})})
    start_stream(); shot('25_gear')

@step
def default_layout():
    reset(layout={}); start_stream(); open_editor(); shot('26_default_layout')

@step
def other_screen():
    reset(); start_stream(); open_editor(); tap(*center('key_61')); tap_on('Position'); tap_on('Move left'); tap_on('Undo'); tap_on('Done')
    stop_app(); sh('wm size 1080x1920'); sh('wm density 420'); time.sleep(3)
    start_stream(); shot('27_other_screen')
crashes()
