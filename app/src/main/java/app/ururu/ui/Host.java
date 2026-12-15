package app.ururu.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Isolates the view bindings for the single supported v2 host build. */
final class Host {
    final FrameLayout frame;
    final List<Item> items = new ArrayList<>();
    final Object panel;
    private final Object fragment;
    private final Method add, dispatch, loadIcon, releaseIcon;
    private final Constructor<?> action;

    Host(Object panel) throws ReflectiveOperationException {
        this.panel = panel;
        frame = (FrameLayout) field(panel, "r");
        fragment = field(panel, "a");
        add = fragment.getClass().getMethod("N2");
        List<?> rows = (List<?>) panel.getClass().getMethod("i").invoke(panel);
        // The empty home only needs the app picker.
        if (rows.isEmpty()) {
            action = null;
            dispatch = loadIcon = releaseIcon = null;
            return;
        }
        Class<?> callback = Class.forName("com.polestar.superclone.component.fragment.o");
        Class<?> entry = Class.forName("com.polestar.superclone.component.fragment.a");
        action = callback.getConstructor(panel.getClass(), entry, int.class);
        dispatch = callback.getMethod("invoke");
        Class<?> icons = Class.forName("com.polestar.clone.a");
        loadIcon = icons.getMethod("b", ImageView.class, String.class, int.class, Bitmap.class,
                Object.class, Class.forName("com.polestar.clone.a$a"));
        releaseIcon = icons.getMethod("a", ImageView.class);
        for (Object row : rows) {
            items.add(new Item(row));
        }
    }

    private static Object field(Object obj, String name) throws ReflectiveOperationException {
        return obj.getClass().getField(name).get(obj);
    }

    void choose() throws ReflectiveOperationException {
        add.invoke(fragment);
    }

    final class Item {
        final String title, pkg;
        final int id;
        final long created, rowId;
        private final Object open;
        private final Bitmap icon;

        Item(Object row) throws ReflectiveOperationException {
            title = (String) field(row, "b");
            Object app = field(row, "a");
            pkg = (String) field(app, "b");
            id = (int) app.getClass().getMethod("a").invoke(app);
            created = (long) field(app, "g");
            rowId = (long) field(app, "a");
            icon = (Bitmap) field(app, "l");
            // Use the same tap handler as the original grid, including permission checks.
            open = action.newInstance(panel, row, 1);
        }

        void launch() throws ReflectiveOperationException {
            dispatch.invoke(open);
        }

        void bind(ImageView image) throws ReflectiveOperationException {
            loadIcon.invoke(null, image, pkg, id, icon, image, null);
        }

        void settings(Context context) {
            context.startActivity(new Intent()
                .setClassName(context, "com.polestar.superclone.component.activity.CloneSettingsActivity")
                .putExtra("app_packagename", pkg).putExtra("app_userid", id)
                .putExtra("clone_row", rowId).putExtra("clone_created", created));
        }
    }

    void release(ImageView image) {
        try { releaseIcon.invoke(null, image); }
        catch (ReflectiveOperationException ignored) { image.setImageDrawable(null); }
    }
}
