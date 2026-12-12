package in.chittesh.expenses;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.IntConsumer;

final class RingView extends View {
    private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private int track;
    private int[] shades;
    private double[] ends;
    private IntConsumer select;
    private int pressed=-1;
    int active=-1;

    public RingView(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(18*getResources().getDisplayMetrics().density);
        // Each slice has an equivalent focusable button in the legend.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void bind(long[] values,long total,int[] shades,int track,IntConsumer select) {
        this.shades=shades;
        this.track=track;
        this.select=select;
        ends=new double[values.length];
        long sum=0;
        for(int i=0;i<values.length;i++) {
            sum=Math.addExact(sum,values[i]);
            ends[i]=total==0?0:360.0*sum/total;
        }
        invalidate();
    }

    private int slice(float x,float y) {
        double dx=x-getWidth()/2.0, dy=y-getHeight()/2.0;
        double distance=Math.hypot(dx,dy);
        double radius=Math.min(getWidth(),getHeight())/2.0;
        if(distance>radius || distance<radius-stroke.getStrokeWidth()*1.5) return -1;
        double angle=(Math.toDegrees(Math.atan2(dy,dx))+450)%360;
        for(int i=0;i<ends.length;i++) if(angle<ends[i]) return i;
        return -1;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed=slice(event.getX(),event.getY());
                return pressed>=0;
            case MotionEvent.ACTION_UP:
                if(pressed>=0 && pressed==slice(event.getX(),event.getY())) performClick();
                pressed=-1;
                break;
            case MotionEvent.ACTION_CANCEL: pressed=-1; break;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        if(pressed>=0) select.accept(pressed);
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if(ends==null) return;
        float x=getWidth()/2f,y=getHeight()/2f;
        float radius=Math.min(x,y)-stroke.getStrokeWidth()/2;
        bounds.set(x-radius,y-radius,x+radius,y+radius);
        stroke.setColor(track);
        canvas.drawOval(bounds,stroke);
        double start=0;
        for(int i=0;i<ends.length;i++) {
            stroke.setColor(shades[i]);
            stroke.setAlpha(active<0 || active==i?255:64);
            canvas.drawArc(bounds,(float)(start-90),(float)(ends[i]-start),false,stroke);
            start=ends[i];
        }
    }
}
