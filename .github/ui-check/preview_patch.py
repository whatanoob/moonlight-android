"""Changes the checked-out sources so that the stream screen opens without connecting to a host."""
def sub(path, *pairs):
    text = open(path, newline='').read()
    for old, new in pairs:
        assert text.count(old) == 1, (path, text.count(old), old)
        text = text.replace(old, new)
    open(path, 'w', newline='').write(text)

sub('app/src/main/java/com/limelight/Game.java',
    ('                conn.start(new LowLatencyAudioRenderer(Game.this, prefConfig.enableAudioFx),\n                        decoderRenderer, Game.this);',
     '                spinner.dismiss();\n                hideSystemUi(200);'),
    ('        backgroundTouchView.setOnTouchListener(this);\n',
     '        backgroundTouchView.setOnTouchListener(this);\n'
     '        streamContainer.getSurfaceView().setForeground(new android.graphics.drawable.GradientDrawable(\n'
     '                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,\n'
     '                new int[] { 0xFF2F5D7C, 0xFF4C7A4F, 0xFFB98F4A }));\n'))
sub('app/build.gradle', ('include "x86", "x86_64", "armeabi-v7a", "arm64-v8a"', 'include "x86_64"'))
