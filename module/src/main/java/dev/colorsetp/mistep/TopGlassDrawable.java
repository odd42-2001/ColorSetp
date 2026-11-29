package dev.colorsetp.mistep;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Cached blurred wallpaper provides colour diffusion without per-frame blur work. */
final class TopGlassDrawable extends Drawable {
    private final Bitmap wallpaper;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint wash=new Paint(Paint.ANTI_ALIAS_FLAG);
    TopGlassDrawable(Bitmap bitmap){
        wallpaper=bitmap;
        ColorMatrix colours=new ColorMatrix();colours.setSaturation(.7f);
        paint.setColorFilter(new ColorMatrixColorFilter(colours));
    }
    @Override protected void onBoundsChange(Rect r){
        wash.setShader(new LinearGradient(0,r.top,r.right,r.bottom,
                new int[]{0x99e4e8ef,0x70dde2ee,0x88e9edf3},null,Shader.TileMode.CLAMP));
    }
    @Override public void draw(Canvas c){
        if(wallpaper==null||wallpaper.isRecycled())return;
        c.drawBitmap(wallpaper,null,getBounds(),paint);c.drawRect(getBounds(),wash);
    }
    @Override public void setAlpha(int a){paint.setAlpha(a);wash.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
