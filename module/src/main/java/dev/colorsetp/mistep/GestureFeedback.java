package dev.colorsetp.mistep;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.WindowManager;

/** Small, non-touchable visual guide; updates are coalesced onto display frames. */
final class GestureFeedback extends View {
    private final WindowManager wm;
    private final Paint fill=new Paint(3),stroke=new Paint(3),text=new Paint(3);
    private final RectF bounds=new RectF();
    private boolean attached;
    private String label="";
    GestureFeedback(Context context){
        super(context);wm=(WindowManager)context.getSystemService(Context.WINDOW_SERVICE);
        fill.setColor(0x2846c5bc);stroke.setColor(0xff8ae9de);stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3*getResources().getDisplayMetrics().density);
        text.setColor(0xffffffff);text.setTextSize(15*getResources().getDisplayMetrics().scaledDensity);
        text.setTextAlign(Paint.Align.CENTER);
    }
    void show(Rect rect,String label){
        if(rect==null)return;bounds.set(rect);this.label=label;
        if(!attached){
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
            lp.setTitle("ColorSetpGestureFeedback");lp.layoutInDisplayCutoutMode=3;
            try{wm.addView(this,lp);attached=true;}catch(Throwable e){return;}
        }
        setAlpha(1);postInvalidateOnAnimation();
    }
    void corner(float x,float y,float progress,boolean closing){
        float radius=(18+30*Math.min(1,progress))*getResources().getDisplayMetrics().density;
        show(new Rect(Math.round(x-radius),Math.round(y-radius),Math.round(x+radius),Math.round(y+radius)),
                progress>=1?(closing?"松手退出":"松手进入"):"斜滑一步");
    }
    void hide(){
        if(attached){try{wm.removeViewImmediate(this);}catch(Throwable ignored){}attached=false;}
    }
    @Override protected void onDraw(Canvas c){
        c.drawRoundRect(bounds,24,24,fill);c.drawRoundRect(bounds,24,24,stroke);
        c.drawText(label,bounds.centerX(),Math.max(text.getTextSize()+12,bounds.top-14),text);
    }
}
