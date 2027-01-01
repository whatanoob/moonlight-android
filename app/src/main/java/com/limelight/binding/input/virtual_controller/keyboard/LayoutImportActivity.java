package com.limelight.binding.input.virtual_controller.keyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import com.limelight.Game;
import com.limelight.R;
import com.limelight.utils.FileUriUtils;

import org.json.JSONException;

/**
 * Imports a layout from a file while streaming. The stream can't stay open behind the system's file
 * picker, so this activity opens it again once a file was chosen.
 */
public class LayoutImportActivity extends Activity {
    private static final String EXTRA_STREAM = "Stream";
    private static final String EXTRA_LAYOUT = "Layout";
    private static final int REQUEST_FILE = 1;

    /** @param layout the saved layout to replace */
    static void start(Game game, String layout) {
        Intent intent = new Intent(game, LayoutImportActivity.class);
        intent.putExtra(EXTRA_STREAM, game.getIntent());
        intent.putExtra(EXTRA_LAYOUT, layout);
        game.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQUEST_FILE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                LayoutFile file = LayoutFile.read(FileUriUtils.openUriForRead(this, data.getData()));
                file.saveTo(this, getIntent().getStringExtra(EXTRA_LAYOUT));
                Toast.makeText(this, R.string.pref_import_success, Toast.LENGTH_SHORT).show();
            } catch (JSONException e) {
                Toast.makeText(this, R.string.wrong_import_format, Toast.LENGTH_SHORT).show();
            }
        }
        startActivity(getIntent().getParcelableExtra(EXTRA_STREAM));
        finish();
    }
}
