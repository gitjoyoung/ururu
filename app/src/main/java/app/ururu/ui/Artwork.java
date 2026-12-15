package app.ururu.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Density-independent app stack. The compact version is used in the library header. */
final class Artwork extends View {
    private final boolean compact, dark;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Artwork(Context context, boolean compact, boolean dark) {
        super(context);
        this.compact = compact;
        this.dark = dark;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void fill(int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void stroke(int color, float width) {
        fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(width);
    }

    private void gradient(int a, int b) {
        fill(Color.WHITE);
        p.setShader(new LinearGradient(-55, -64, 56, 66, a, b, Shader.TileMode.CLAMP));
    }

    private void plate(Canvas c, int y, int index) {
        c.save();
        c.translate(0, y);
        c.scale(1, .58f);
        c.rotate(45);
        boolean top = index == 2;
        for (int z = 8; z >= 0; z -= 2) {
            c.save();
            c.translate(z, z);
            gradient(top ? 0xff8375ff : dark ? 0xff454559 : 0xffc9c9e4,
                     top ? 0xff4339ae : dark ? 0xff191925 : 0xff8885ae);
            c.drawRoundRect(-64,-64,64,64,20,20,p);
            c.restore();
        }
        if (top) gradient(0xffbdb4ff, 0xff5748e6);
        else if (dark) gradient(0xff53536c, 0xff222231);
        else gradient(0xfffcfcff, 0xffbcbadf);
        c.drawRoundRect(-64,-64,64,64,20,20,p);
        stroke(top ? 0xcfffffff : 0x65cac6ff, 1.5f);
        c.drawRoundRect(-64,-64,64,64,20,20,p);
        if (top) {
            stroke(0xfaffffff, 6);
            c.drawRoundRect(-27,-27,12,12,10,10,p);
            c.drawRoundRect(-11,-11,28,28,10,10,p);
        }
        c.restore();
    }

    @Override protected void onDraw(Canvas c) {
        float scale = Math.min(getHeight() / 245f, getWidth() / (compact ? 224f : 324f));
        c.translate(getWidth() / 2f, getHeight() / 2f);
        c.scale(scale, scale);
        fill(Color.WHITE);
        p.setShader(new RadialGradient(0,0,compact ? 108 : 120,dark ? 0x605b4ce6 : 0x405b4ce6,
                0x005b4ce6, Shader.TileMode.CLAMP));
        c.drawCircle(0,0,163,p);
        if (!compact) {
            for (int i = -11; i <= 11; i++) for (int j = -7; j <= 7; j++) {
                int alpha = (int)(95 - i*i*.76 - j*j*1.85);
                if (alpha <= 0) continue;
                fill((alpha << 24) | (dark ? 0xaca2ff : 0x7163de));
                c.drawCircle(i*16, j*16, .88f, p);
            }
            for (int i = 0; i < 3; i++) {
                stroke((dark ? 0x38a39cff : 0x386659c3) - i*0x0e000000, .85f);
                float r = 95 + i*22;
                c.drawOval(-r*1.12f, 15-r*.59f, r*1.12f, 15+r*.59f, p);
            }
        }
        plate(c, 36, 0);
        plate(c, 0, 1);
        plate(c, -36, 2);
        if (!compact) {
            stroke(dark ? 0xffb7b4ff : 0xff7568dc, 1.6f);
            for (int[] star : new int[][]{{-108,-45,4},{102,55,3},{87,-77,3}}) {
                int x=star[0], y=star[1], a=star[2];
                c.drawLine(x-a,y,x+a,y,p);
                c.drawLine(x,y-a,x,y+a,p);
            }
        }
    }
}
