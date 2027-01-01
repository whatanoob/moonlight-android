import glob, json, time
from device import *

adb('root'); time.sleep(3); adb('wait-for-device')
sh('wm size 1220x2712'); sh('wm density 440')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1')
sh('settings put secure immersive_mode_confirmations confirmed', check=False)
adb('install', '-r', glob.glob('app/build/outputs/apk/nonRoot_game/debug/*x86_64*.apk')[0])
sh(f'am start -W -n {PKG}/com.limelight.PcView', check=False); time.sleep(8)
stop_app()

fixture = json.load(open('.github/ui-check/sample_layout.json'))
write_prefs(f'{PKG}_preferences', {'checkbox_enable_keyboard': True, 'checkbox_remember_zoom_pan': True})
write_prefs('OSC_Keyboard', fixture['layout'])
write_prefs('specialPrefs', {'special_key': json.dumps(fixture['customKeys'])})

start_stream()
shot('01_stream')
crashes()
