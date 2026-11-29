package dev.colorsetp.mistep;
import android.content.Context;
import android.graphics.*;
import android.view.View;
/** Static wallpaper in the unused corners of a live, sheared SurfaceView. */
final class SideTiltMask extends View {
    private final WallpaperCropDrawable wallpaper;
    private final Path card=new Path();
    SideTiltMask(Context context,Bitmap bitmap,MiStepLayout layout,int index,int tint,float radius) {
        super(context);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        int[] bounds=layout.cellBounds(index);
        wallpaper=new WallpaperCropDrawable(bitmap,layout.width,layout.height,bounds[0],bounds[1],tint);
        float width=layout.sideSourceWidth()*layout.cellScale(index);
        float height=layout.height*layout.cellScaleY(index);
        card.addRoundRect(new RectF(0,0,width,height),radius,radius,Path.Direction.CW);
        Matrix matrix=new Matrix();matrix.setValues(new float[]{1,0,layout.cellContentX(index),
                layout.cellSkew(index),1,layout.cellContentY(index),0,0,1});card.transform(matrix);
        setWillNotDraw(false);
    }
    @Override protected void onDraw(Canvas canvas){
        int save=canvas.save();canvas.clipOutPath(card);
        wallpaper.setBounds(0,0,getWidth(),getHeight());wallpaper.draw(canvas);
        canvas.restoreToCount(save);
    }
}
