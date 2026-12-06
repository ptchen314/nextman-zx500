package dev.walkman.zx507.modes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The top of the About page, laid out as Nextman's Device information header for the NW-ZX300
 * (kevin0216/Patchman, zx300-port, ui/info/InfoHeader.qml): a line drawing of the player, the
 * model in the thin weight, a rule, the nextman wordmark with "by" and the build's date and
 * time beside it, and one line under it. Positions and sizes are Nextman's, given on its
 * 480-pixel-wide screen; here one of those pixels is the view's width / 480.
 */
final class AboutHeader extends View {
    private static final float W = 480f;
    private static final float HEIGHT = 297f;

    private final Drawable mArt;
    private final Bitmap mWordmark;
    private final String mModel;
    private final String mBy;
    private final String mVersion;
    private final String mFooter;
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint mRule = new Paint();
    private final Paint mBitmap = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();

    AboutHeader(Context c, String model, String by, String version, String footer) {
        super(c);
        mArt = c.getDrawable(R.drawable.zx507_line);
        mWordmark = BitmapFactory.decodeResource(c.getResources(), R.drawable.nextman_wordmark);
        mModel = model;
        mBy = by;
        mVersion = version;
        mFooter = footer;
        mText.setColor(Style.TEXT);
        mRule.setColor(Style.TEXT);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(w / W * HEIGHT));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float u = getWidth() / W;

        // The drawing, 113 high and centred, its top at 31.
        float artH = 113 * u;
        float artW = artH * mArt.getIntrinsicWidth() / mArt.getIntrinsicHeight();
        int left = Math.round((getWidth() - artW) / 2);
        mArt.setBounds(left, Math.round(31 * u), Math.round(left + artW), Math.round(31 * u + artH));
        mArt.draw(canvas);

        // The model, 34 in the thin weight, centred on the baseline 187.
        text(Style.LIGHT, 34 * u, 0);
        canvas.drawText(mModel, (getWidth() - mText.measureText(mModel)) / 2, 187 * u, mText);

        // The rule, 430 x 2 at (25, 208).
        canvas.drawRect(25 * u, 208 * u, 455 * u, 210 * u, mRule);

        // The wordmark, 255 x 46 at (24, 225), its baseline on 270.
        float wordRight = 24 * u;
        if (mWordmark != null) {
            mRect.set(24 * u, 225 * u, (24 + mWordmark.getWidth()) * u,
                    (225 + mWordmark.getHeight()) * u);
            canvas.drawBitmap(mWordmark, null, mRect, mBitmap);
            wordRight = mRect.right;
        }

        // "by", 15 on the baseline 249, and the version, 20 on 270, 12 right of the wordmark;
        // the version is made smaller when it does not fit before the rule's end.
        float x = wordRight + 12 * u;
        text(Typeface.DEFAULT, 15 * u, 0);
        canvas.drawText(mBy, x, 249 * u, mText);
        float size = 20 * u;
        text(Typeface.DEFAULT, size, -0.85f / 20);
        while (size > 11 * u && x + mText.measureText(mVersion) > 455 * u) {
            size -= u;
            mText.setTextSize(size);
        }
        canvas.drawText(mVersion, x, 270 * u, mText);

        // One line under it, 15 in the thin weight at x 24 on the baseline 292.
        text(Style.LIGHT, 15 * u, 0);
        canvas.drawText(mFooter, 24 * u, 292 * u, mText);
    }

    private void text(Typeface face, float size, float letterSpacing) {
        mText.setTypeface(face);
        mText.setTextSize(size);
        mText.setLetterSpacing(letterSpacing);
    }
}
