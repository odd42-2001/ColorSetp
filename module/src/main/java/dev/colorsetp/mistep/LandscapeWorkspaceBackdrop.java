package dev.colorsetp.mistep;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Draw only the desktop around live windows, never over their contents. */
final class LandscapeWorkspaceBackdrop extends Drawable {
    private final WallpaperCropDrawable wallpaper;
    private final Path windows = new Path();
    private final RectF[] cards = new RectF[MiStepLayout.CELL_COUNT];
    private final android.graphics.Matrix[] cardTransforms=new android.graphics.Matrix[MiStepLayout.CELL_COUNT];
    private final float cardRadius;

    LandscapeWorkspaceBackdrop(Bitmap bitmap, MiStepLayout layout, int tint, float radius) {
        wallpaper = new WallpaperCropDrawable(bitmap, layout.width, layout.height, 0, 0, tint);
        cardRadius = radius / 3f;
        windows.addRoundRect(new RectF(layout.mainOffsetX, layout.mainOffsetY,
                layout.mainOffsetX + layout.mainDispWidth,
                layout.mainOffsetY + layout.mainDispHeight), radius, radius, Path.Direction.CW);
        for (int i = 0; i < MiStepLayout.CELL_COUNT; i++) {
            int[] r = layout.cellBounds(i);
            cards[i] = new RectF(0,0,layout.sideSourceWidth()*layout.cellScale(i),layout.height*layout.cellScaleY(i));
            android.graphics.Matrix matrix=new android.graphics.Matrix();
            matrix.setValues(new float[]{1,0,r[0]+layout.cellContentX(i),layout.cellSkew(i),1,r[1]+layout.cellContentY(i),0,0,1});
            cardTransforms[i]=matrix;
            Path shape=new Path();shape.addRoundRect(cards[i],cardRadius,cardRadius,Path.Direction.CW);
            shape.transform(matrix);windows.addPath(shape);
        }
    }

    @Override public void draw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipOutPath(windows);
        wallpaper.setBounds(getBounds());
        wallpaper.draw(canvas);
        canvas.restoreToCount(save);
    }
    @Override public void setAlpha(int alpha) { wallpaper.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { wallpaper.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
