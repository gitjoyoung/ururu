package app.ururu.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PorterDuff;
import java.io.IOException;
import java.io.InputStream;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Launch screen shown while a clone starts: the 0RIGIN mark and nothing else. */
public final class LoadingScreen {
    private LoadingScreen() {}

    public static void show(Activity activity) {
        float d = activity.getResources().getDisplayMetrics().density;
        Bitmap mark;
        try (InputStream stream = activity.getAssets().open("zerorigin.webp")) {
            mark = BitmapFactory.decodeStream(stream);
        } catch (IOException unavailable) {
            mark = null;
        }

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);

        ImageView logo = new ImageView(activity);
        logo.setImageBitmap(mark);
        logo.setContentDescription("0RIGIN");
        column.addView(logo, new LinearLayout.LayoutParams((int) (112 * d), (int) (112 * d)));

        TextView name = text(activity, "0RIGIN 제로리진", 22, Color.WHITE, true);
        name.setPadding(0, (int) (20 * d), 0, 0);
        column.addView(name);
        TextView tagline = text(activity, "철학 입문 커뮤니티 · 0rigin.space", 13, 0xFF9A9A9A, false);
        tagline.setPadding(0, (int) (6 * d), 0, (int) (28 * d));
        column.addView(tagline);

        ProgressBar spinner = new ProgressBar(activity);
        spinner.setIndeterminate(true);
        spinner.getIndeterminateDrawable().setColorFilter(0xFFBDBDBD, PorterDuff.Mode.SRC_IN);
        column.addView(spinner, new LinearLayout.LayoutParams((int) (28 * d), (int) (28 * d)));

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(Color.BLACK);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        activity.getWindow().setStatusBarColor(Color.BLACK);
        activity.getWindow().setNavigationBarColor(Color.BLACK);
        activity.setContentView(root);
    }

    private static TextView text(Activity activity, String value, int sp, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return view;
    }
}
