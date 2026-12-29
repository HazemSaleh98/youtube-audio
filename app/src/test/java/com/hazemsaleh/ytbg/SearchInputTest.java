package com.hazemsaleh.ytbg;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SearchInputTest {

    private View find(View v, Class<?> type) {
        if (type.isInstance(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = find(g.getChildAt(i), type);
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test
    public void typingInSearchDoesNotCrash() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        ViewGroup contentView = a.findViewById(android.R.id.content);
        View rootView = contentView.getChildAt(0);
        LinearLayout column = (LinearLayout) ((ViewGroup) rootView).getChildAt(0);
        LinearLayout nav = (LinearLayout) column.getChildAt(column.getChildCount() - 1);
        nav.getChildAt(1).performClick();   // Search tab
        org.robolectric.shadows.ShadowLooper.idleMainLooper();

        EditText field = (EditText) find(rootView, EditText.class);
        assertNotNull("search field not found", field);
        field.requestFocus();
        String typed = "oud nights";
        for (int i = 1; i <= typed.length(); i++) {
            field.setText(typed.substring(0, i));
            field.setSelection(field.getText().length());
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
        }
        assertTrue(field.getText().toString().equals(typed));
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        c.pause().stop().destroy();
    }
}
