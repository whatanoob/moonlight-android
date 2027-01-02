import glob, html, io, json, re, time, traceback
from PIL import Image
from device import *

adb('root'); time.sleep(3); adb('wait-for-device')
# The emulator is slow enough for other apps to stop responding
sh('settings put global hide_error_dialogs 1')
if find('Wait'): tap_on('Wait')
WIDTH, HEIGHT = 2712, 1220
sh(f'wm size {HEIGHT}x{WIDTH}'); sh('wm density 440')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1')
sh('settings put secure immersive_mode_confirmations confirmed', check=False)
adb('install', '-r', glob.glob('app/build/outputs/apk/nonRoot_game/debug/*x86_64*.apk')[0])
sh(f'am start -W -n {PKG}/com.limelight.PcView', check=False); time.sleep(8)
stop_app()

# A layout and custom keys of an older version
fixture = json.load(open('.github/ui-check/sample_layout.json'))
DEFAULTS = {'checkbox_enable_keyboard': True, 'checkbox_remember_zoom_pan': True}
SHARED, OWN = 'OSC_Keyboard', 'OSC_Keyboard_app_0_1'
FACTORS = {'BUTTON': 1, 'DPAD': 2.5, 'STICK': 2.5, 'TOUCHPAD': 4}
BUTTON_SIZE = 135

def reset(defaults=DEFAULTS, layout=fixture['layout'], custom=True):
    stop_app()
    sh(f'rm -f /data/data/{PKG}/shared_prefs/*.xml')
    write_prefs('_has_set_default_values', {'_has_set_default_values': True})
    write_prefs(f'{PKG}_preferences', defaults)
    write_prefs(SHARED, layout)
    if custom: write_prefs('specialPrefs', {'special_key': json.dumps(fixture['customKeys'])})

def saved(key, name=SHARED):
    m = re.search(r'name="%s">([^<]*)<' % re.escape(key), read_prefs(name))
    return json.loads(html.unescape(m.group(1))) if m else None

def controls(name=SHARED):
    return saved('controls', name) or []

def control(id, name=SHARED):
    return next((c for c in controls(name) if c['id'] == id), None)

def center(id, name=SHARED):
    c = control(id, name)
    return c['x'] * WIDTH, c['y'] * HEIGHT

def size(id, name=SHARED):
    c = control(id, name)
    return c['width'] * FACTORS[c['type']] * BUTTON_SIZE, c['height'] * FACTORS[c['type']] * BUTTON_SIZE

def texts():
    return [n.get('text') or n.get('content-desc') for n in nodes() if n.get('text') or n.get('content-desc')]

def back(wait=1.2):
    sh('input keyevent 4'); time.sleep(wait)

def open_menu(page):
    back(); return tap_on(page)

def open_editor():
    open_menu('Controls'); return tap_on('Edit layout', wait=1.5)

def done(): tap_on('Done', wait=1)

def scroll(x=700, distance=700):
    swipe(x, 1000, x, 1000 - distance, 500, 0.8)

def scroll_to(text, x=700, exact=True):
    for _ in range(8):
        hit = find(text, exact=exact)
        if hit and hit[3][3] - hit[3][1] > 25 and hit[2] < HEIGHT - 60: return hit
        scroll(x, 450)
    print(f'!! not found by scrolling: {text!r}'); print(texts())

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
def converting():
    reset(); start_stream(); shot('a1_converted')
    expect('all visible buttons are converted', len(controls()), 14)
    expect('zoom keys keep their ID', control('custom_zoom1')['bindings'], [['APP_ZOOM']])
    expect('custom key keeps its name', (control('custom_steam')['label'], control('custom_steam')['bindings']), ('Steam', [['KEY_CTRL', 'KEY_ALT', 'KEY_TAB']]))
    near('same place as before', center('key_61'), (2494 + 77, 743), 30)

@step
def menu_pages():
    back(); shot('b1_stream'); print(texts())
    tap_on('Controls'); shot('b2_controls'); print(texts())
    tap_on('On-screen controls'); shot('b3_hidden'); tap_on('On-screen controls')
    tap_on('Touch'); shot('b4_touch'); print(texts())
    tap_on('Absolute touch'); shot('b5_absolute')
    tap_on('Trackpad'); shot('b6_trackpad'); scroll(); shot('b7_trackpad_settings')
    bar = find('Cursor speed', [n for n in nodes() if 'SeekBar' in n.get('class')])
    if bar: tap(bar[3][2] - 150, bar[2]); print(read_prefs(f'{PKG}_preferences').count('touchpad_sensitivity')); shot('b8_faster')
    tap_on('Hold, then slide'); scroll(); shot('b9_bottom')
    scroll(distance=-900); scroll(distance=-900); tap_on('Multi touch'); scroll(); shot('b10_multi')
    tap_on('PC'); shot('b11_pc')
    tap(2300, 600, 1); expect('tapping outside closes the menu', 'Upload Clipboard' in texts(), False)
    back(); expect('opens on the last page', 'Upload Clipboard' in texts(), True); back()

@step
def editing_menu_keys():
    open_menu('Keys'); shot('c1_keys'); print(texts())
    scroll_to('Edit keys'); tap_on('Edit keys'); scroll(distance=-900); scroll(distance=-900); shot('c2_editing')
    tap_on('Add a key', wait=1); shot('c3_picker'); tap_on('Press several together'); tap_on('Ctrl'); tap_on('Enter'); shot('c4_combined'); done()
    shot('c5_added'); keys = saved('keys', 'MenuKeys'); expect('key was added', keys[0]['bindings'], ['KEY_CTRL', 'KEY_ENTER'])
    tap_on('Ctrl + Enter', wait=1); shot('c6_options'); tap_on('Name', wait=1.5); sh('input text Send'); sh('input keyevent 66'); time.sleep(1)
    tap_on('Move down', wait=1); shot('c7_renamed')
    keys = saved('keys', 'MenuKeys'); expect('renamed and moved', (keys[1]['label'], keys[1]['bindings']), ('Send', ['KEY_CTRL', 'KEY_ENTER']))
    count = len(keys); tap_on('Remove'); expect('first key was removed', (len(saved('keys', 'MenuKeys')), saved('keys', 'MenuKeys')[0]['label']), (count - 1, 'Send'))
    tap_on('Done'); shot('c8_done'); back()

@step
def controller_in_the_menu():
    open_menu('Touch')
    # The first key only shows the focus
    for key in ('DPAD_RIGHT', 'DPAD_RIGHT', 'DPAD_DOWN', 'DPAD_DOWN', 'DPAD_DOWN', 'BUTTON_A'): sh(f'input gamepad keyevent {key}'); time.sleep(0.4)
    shot('c9_with_a_controller'); print([n.get('bounds') for n in nodes() if n.get('focused') == 'true']); back()

@step
def selecting_and_resizing():
    reset(); start_stream(); open_editor(); shot('d1_editor')
    tap(*center('key_61')); expect('tapped control is selected', 'Exact values' in texts(), True); shot('d2_selected')
    tap_on('Exact values')
    value = [n for n in nodes() if (n.get('text') or '').endswith('×')][0]
    x1, y1, x2, y2 = map(int, re.findall(r'-?\d+', value.get('bounds')))
    tap((x1 + x2) / 2, (y1 + y2) / 2, 1.5); sh('input text 1.5'); sh('input keyevent 66'); time.sleep(1)
    expect('typed size', (control('key_61')['width'], control('key_61')['height']), (1.5, 1.5)); tap_on('Exact values')
    (x, y), (w, h) = center('key_61'), size('key_61'); left, top = x - w / 2 - 14, y - h / 2 - 14
    swipe(left, top, left - 100, top - 100, 900); c = control('key_61')
    expect('corner keeps the shape', c['width'] == c['height'] > 2, True)
    tap_on('Undo'); expect('undone', control('key_61')['width'], 1.5); tap_on('Redo'); expect('redone', control('key_61')['width'], c['width'])
    tap_on('Undo'); tap_on('Undo')

@step
def moving():
    tap(*center('key_8')); x, y = center('key_8')
    swipe(900, 900, 1200, 900, 900); near('moved by the distance of the finger', center('key_8'), (x + 280, y), 45); tap_on('Undo')
    hold(*center('m_3')); expect('two are selected', '2 controls' in texts(), True)
    a, b = center('key_8'), center('m_3'); shot_while_dragging('d3_dragging_two', *a, a[0] + 500, a[1] - 300)
    c, d = center('key_8'), center('m_3'); near('they move together', (d[0] - c[0], d[1] - c[1]), (b[0] - a[0], b[1] - a[1]), 2); tap_on('Undo')
    x, y = center('key_10'); x2, y2 = center('key_8'); tap(1300, 900)
    shot_while_dragging('d4_guides', x, y, x + 300, y2 + 25); near('in a row with the other one', center('key_10')[1:], (y2,), 1); tap_on('Undo')

@step
def changing_what_a_button_does():
    tap(1300, 900); tap(*center('key_61')); tap(*center('key_61'), 1.2); shot('e1_settings'); print(texts())
    tap_on('When pressed', wait=1.2); shot('e2_keyboard'); tap_on('Mouse'); shot('e3_mouse'); tap_on('Gamepad'); shot('e4_gamepad'); tap_on('Extra'); shot('e5_extra')
    tap_on('Gamepad'); tap_on('A', wait=1.2); expect('button is A of the gamepad now', control('key_61')['bindings'], [['PAD_A']]); shot('e6_changed')
    tap_on('Toggle'); expect('toggles', control('key_61').get('mode'), 'TOGGLE')
    tap_on('When pressed', wait=1.2); tap_on('Keyboard'); tap_on('Press several together'); tap_on('A'); tap_on('Shift'); scroll_to('B'); tap_on('B'); print(texts()[:4]); done()
    expect('combined', control('key_61')['bindings'], [['PAD_A', 'KEY_SHIFT', 'KEY_B']])

@step
def changing_how_it_looks():
    tap_on('Look'); shot('f1_look'); print(texts())
    tap_on('Label', wait=1.5); sh('input text Go'); sh('input keyevent 66'); time.sleep(1); expect('label', control('key_61')['label'], 'Go')
    scroll_to('Square'); tap_on('Square'); expect('shape', control('key_61')['shape'], 'SQUARE'); shot('f2_shape')
    scroll_to('Color: Yellow'); tap_on('Color: Yellow'); scroll_to('Fill: Blue'); tap_on('Fill: Blue'); shot('f3_colors')
    c = control('key_61'); expect('colors', (c['color'], c['fillColor']), ('#FACC15', '#60A5FA'))
    scroll_to('Fill: Custom'); tap_on('Fill: Custom', wait=1.2); shot('f4_custom'); tap_on('OK') or back()
    scroll_to('Use this look for all'); shot('f5_bottom'); tap_on('Default opacity'); scroll(); shot('f6_opacity')
    scroll_to('Use this look for all'); tap_on('Use this look for all'); tap(1900, 1150, 1.2); shot('f7_all')
    expect('all have the look', {c.get('color') for c in controls()}, {'#FACC15'})
    for _ in range(3): tap_on('Undo')
    shot('f8_undone'); done(); shot('f9_closed')

@step
def adding():
    reset(custom=False); start_stream(); open_editor(); tap_on('Add controls', wait=1.2); shot('g1_add'); print(texts())
    tap_on('Buttons', wait=1.2); scroll_to('Q'); tap_on('Q'); tap_on('E'); tap_on('Mouse'); tap_on('Scroll up'); shot('g2_several'); tap_on('Add 3 buttons', wait=1.2); shot('g3_added')
    expect('three were added', [c['bindings'] for c in controls()[-3:]], [[['KEY_Q']], [['KEY_E']], [['WHEEL_UP']]])
    tap_on('Undo')
    for name, type in (('Stick', 'STICK'), ('D-pad', 'DPAD'), ('Touchpad', 'TOUCHPAD')):
        tap_on('Add controls', wait=1.2); tap_on(name, wait=1.5); shot('g4_' + type.lower()); print(texts())
        expect(f'{name} was added', (controls()[-1]['type'], controls()[-1]['width']), (type, 1))
        if name == 'Stick': tap_on('WASD'); expect('stick is WASD', controls()[-1]['bindings'][:4], [['KEY_W'], ['KEY_D'], ['KEY_S'], ['KEY_A']]); tap_on('Mouse'); scroll(2000); shot('g5_stick_mouse')
        back()
    tap_on('Remove'); tap_on('Add controls', wait=1.2); tap_on('Zoom key', wait=1.5); shot('g6_zoom'); back()
    tap_on('More'); tap_on('Duplicate', wait=1); expect('duplicated', (controls()[-1]['bindings'], controls()[-1]['id'] != controls()[-2]['id']), ([['APP_ZOOM']], True))
    tap_on('More'); tap_on('Remove all controls'); tap_on('Add controls', wait=1.2); tap_on('Whole gamepad', wait=1.2); shot('g7_gamepad'); done(); shot('g8_gamepad_done')

@step
def touching_controls():
    ids = {c['bindings'][0][0]: c['id'] for c in controls()}
    for name, binding, dx, dy in (('stick', 'LEFT_STICK_UP', 90, -60), ('dpad', 'PAD_UP', 110, 0), ('button', 'PAD_A', 0, 0)):
        x, y = center(ids[binding]); shot_while_dragging('h_' + name, x + (1 if name != 'dpad' else 90), y, x + dx, y + dy)

@step
def own_layout_and_clipboard():
    reset(); start_stream(); open_editor(); tap_on('More'); tap_on('Copy layout'); time.sleep(3)
    tap_on('Layout: all apps', exact=False, wait=1); tap_on('Its own layout', wait=1)
    tap_on('More'); tap_on('Remove all controls'); expect('all are gone', controls(OWN), []); expect('shared layout is unchanged', len(controls()), 14)
    tap_on('More'); tap_on('Paste layout', wait=1.5); expect('pasted', len(controls(OWN)), 14); shot('i1_pasted')
    tap_on('More'); tap_on('Restore the original layout', wait=1.5); shot('i2_original'); tap_on('Undo', wait=1); expect('undone', len(controls(OWN)), 14); done()
    open_menu('Controls'); shot('i3_menu'); tap_on('Layout', wait=1); shot('i3_layouts'); tap_on('Profile 2', wait=1.2); shot('i4_profile'); back(); shot('i5_profile_shown')

@step
def zoom_views_per_app():
    views = {'': {'custom_zoom1': [2, 0.6, 0.5]}}
    reset(layout={**fixture['layout'], 'zoom': json.dumps(views)}); start_stream(); x, y = center('custom_zoom1')
    tap(x, y, 1); shot('j1_zoomed'); hold(x, y, 1300)
    tap(x, y, 1); hold(x, y, 900, 1); swipe(900, 600, 1200, 600, 600); shot('j2_choosing'); tap(x, y, 1)
    first = saved('zoom').get('0_1', {}).get('custom_zoom1'); print(saved('zoom')); expect('view was saved for this app', bool(first) and first != [2, 0.6, 0.5], True)
    stop_app(); start_stream(app=2); tap(x, y, 1); tap(x, y, 1); hold(x, y, 900, 1); swipe(1200, 600, 900, 600, 600); tap(x, y, 0.4); shot('j3_saved'); time.sleep(0.6)
    print(saved('zoom')); expect('other app has its own view', saved('zoom')['0_2']['custom_zoom1'] != first, True); expect('first app keeps its view', saved('zoom')['0_1']['custom_zoom1'], first)
    stop_app(); start_stream(); tap(x, y, 1); tap(x, y, 1); expect('view survives a restart', saved('zoom')['0_1']['custom_zoom1'], first)

@step
def importing_an_old_file():
    file = {'layoutVersion': 2, 'buttons': {'key_66': {'X': 0.5, 'Y': 0.5, 'SCALE_X': 2, 'SCALE_Y': 2}, 'custom_new': {'X': 0.25, 'Y': 0.5}},
            'customKeys': [{'id': 'new', 'name': 'New', 'keys': ['0x41']}]}
    open('/tmp/shared_layout.json', 'w').write(json.dumps(file)); adb('push', '/tmp/shared_layout.json', '/sdcard/Download/shared_layout.json')
    sh('content call --uri content://media --method scan_file --arg /storage/emulated/0/Download/shared_layout.json', check=False); time.sleep(2)
    open_editor(); tap_on('More'); tap_on('Import from a file', wait=1); tap_on('OK', wait=4)
    if not find('shared_layout.json'):
        tap_on('Show roots', wait=1.5); tap_on('Downloads', wait=2)
    tap_on('shared_layout.json', wait=7); shot('k1_imported')
    expect('imported', sorted(c['bindings'][0][0] for c in controls()), ['KEY_A', 'KEY_ENTER'])

@step
def new_user():
    reset({'checkbox_show_controls': True, 'checkbox_show_layout_gear': True}, {}, False); start_stream(); shot('l1_default')
    open_editor(); shot('l2_default_editor'); done()
    open_menu('Stream'); tap_on('Rotate Screen', wait=4); shot('l3_portrait'); back(); shot('l4_portrait_menu'); back()
    open_menu('Controls'); tap_on('Edit layout', wait=1.5); shot('l5_portrait_editor'); done(); open_menu('Stream'); tap_on('Rotate Screen', wait=4); shot('l6_back')

@step
def showcase():
    def button(x, y, binding, icon='', label='', size=1.2, **look):
        return {'id': f'{binding}', 'type': 'BUTTON', 'bindings': [[binding]], 'x': x, 'y': y, 'width': size, 'height': size, 'icon': icon, 'label': label, **look}
    layout = [
        {'id': 'move', 'type': 'STICK', 'bindings': [['KEY_W'], ['KEY_D'], ['KEY_S'], ['KEY_A']], 'x': 0.11, 'y': 0.7, 'width': 1.15, 'height': 1.15},
        button(0.05, 0.12, 'KEY_ESC', 'pause', size=0.9), button(0.11, 0.12, 'KEY_M', 'map', size=0.9), button(0.17, 0.12, 'KEY_TAB', 'bag', size=0.9),
        button(0.21, 0.5, 'KEY_SHIFT', 'run', size=1, mode='TOGGLE'),
        button(0.95, 0.12, 'APP_ZOOM', size=0.9),
        button(0.89, 0.86, 'PAD_A', fillColor='#4ADE80', color='#4ADE80'), button(0.945, 0.7, 'PAD_B', fillColor='#F87171', color='#F87171'),
        button(0.835, 0.7, 'PAD_X', fillColor='#60A5FA', color='#60A5FA'), button(0.89, 0.54, 'PAD_Y', fillColor='#FACC15', color='#FACC15'),
        button(0.77, 0.87, 'KEY_SPACE', 'jump', shape='SOFT', fillColor='#A78BFA', color='#A78BFA'),
        button(0.77, 0.66, 'MOUSE_LEFT', 'sword', shape='SOFT', fillColor='#A78BFA', color='#A78BFA'),
        button(0.77, 0.45, 'MOUSE_RIGHT', 'shield', shape='SOFT', fillColor='#A78BFA', color='#A78BFA'),
        button(0.36, 0.91, 'KEY_1', shape='SQUARE', size=0.9), button(0.42, 0.91, 'KEY_2', shape='SQUARE', size=0.9), button(0.48, 0.91, 'KEY_3', shape='SQUARE', size=0.9),
        button(0.89, 0.33, 'PAD_RT', shape='PILL', size=1.1)]
    reset({'checkbox_show_controls': True}, {'controls': json.dumps(layout)}, False); start_stream(); expect('all are valid', len(controls()), len(layout)); shot('o1_showcase')
    open_editor(); tap(*center('KEY_SPACE')); tap(*center('KEY_SPACE'), 1.2); shot('o2_action'); tap_on('Look'); shot('o3_look'); scroll_to('Color: Yellow'); shot('o4_colors'); back(); done()

@step
def settings():
    stop_app(); sh(f'am start -W -n {PKG}/com.limelight.preferences.StreamSettings'); time.sleep(4); shot('m1_settings')
    for _ in range(25):
        if find('Show on-screen controls'): break
        swipe(600, 2000, 600, 700, 400, 0.8)
    swipe(600, 1900, 600, 900, 600, 1); shot('m2_controls', 700); print(texts())
    stop_app()

@step
def other_screen():
    reset(); start_stream(); open_editor(); done(); stop_app(); sh('wm size 1080x1920'); sh('wm density 420'); time.sleep(3)
    start_stream(); shot('n1_other_screen'); back(); tap_on('Touch'); shot('n2_menu')
crashes()
