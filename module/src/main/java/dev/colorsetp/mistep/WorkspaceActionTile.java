package dev.colorsetp.mistep;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Original vector actions, with fixed-size glyphs and a full-size touch target. */
final class WorkspaceActionTile extends View {
    private final boolean vpn;
    private boolean active;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    WorkspaceActionTile(Context context,boolean vpn,Runnable action){
        super(context);this.vpn=vpn;
        setContentDescription(vpn?"VPN，选择加速器":"最近应用");
        setFocusable(true);setClickable(true);
        setBackground(MiStepOs4Controls.shape(context,false));
        setOnClickListener(v->action.run());
    }
    void setActive(boolean value){if(active!=value){active=value;setSelected(value);invalidate();}}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float d=getResources().getDisplayMetrics().density;
        float size=Math.min((vpn?22:30)*d,Math.min(getWidth(),getHeight())*.48f);
        int save=canvas.save();
        float centerY=getHeight()*.5f-(vpn?0:10*d);
        canvas.translate((getWidth()-size)/2,centerY-size/2);canvas.scale(size/24,size/24);
        paint.setColor(active?0xff007aff:0xff263344);paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        if(vpn){
            canvas.drawCircle(8,9,4.5f,paint);canvas.drawLine(11.3f,12.3f,20,21,paint);
            canvas.drawLine(17,18,20,15,paint);canvas.drawLine(19,20,22,17,paint);
        }else{
            canvas.drawRoundRect(6,4,21,21,2.5f,2.5f,paint);
            canvas.drawLine(2,16,2,4,paint);canvas.drawLine(2,4,14,4,paint);
        }
        canvas.restoreToCount(save);
        if(!vpn){paint.setStyle(Paint.Style.FILL);paint.setColor(0xff263344);
            paint.setTextSize(11*getResources().getDisplayMetrics().scaledDensity);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("最近应用",getWidth()/2f,centerY+size/2+20*d,paint);}
    }
}
