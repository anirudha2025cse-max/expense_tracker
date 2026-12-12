package in.chittesh.expenses;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.HorizontalScrollView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

final class DayBars extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private Spending.Range range;
    private Map<LocalDate,Long> daily;
    private DateTimeFormatter label;
    private int column,ink,track,selected,pressed=-1;
    private long peak;
    Consumer<LocalDate> onDay;

    public DayBars(Context context) {
        super(context);
        density=getResources().getDisplayMetrics().density;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,11,getResources().getDisplayMetrics()));
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        setFocusable(true);
        setClickable(true);
    }

    void bind(Spending.Range range,Map<LocalDate,Long> daily,int column,int ink,int track,long peak,boolean week) {
        this.range=range;
        this.daily=daily;
        this.column=column;
        this.ink=ink;
        this.track=track;
        this.peak=peak;
        label=DateTimeFormatter.ofPattern(week?"EEE":"d MMM",Locale.ENGLISH);
    }

    void select(LocalDate day,String description) {
        selected=range.index(day);
        setContentDescription(description);
        invalidate();
    }

    @Override protected void onMeasure(int w,int h) {
        // HorizontalScrollView may pass an UNSPECIFIED width even with explicit layout params.
        int content=range==null?0:range.contentWidth(column);
        setMeasuredDimension(resolveSize(content,w),resolveSize(Math.round(124*density+paint.getFontSpacing()),h));
    }

    @Override protected void onDraw(Canvas canvas) {
        if(range==null) return;
        HorizontalScrollView viewport=(HorizontalScrollView)getParent();
        int first=Math.max(0,viewport.getScrollX()/column-1);
        int end=Math.min(range.count(),first+viewport.getWidth()/column+4);
        float bottom=112*density;
        for(int i=first;i<end;i++) {
            LocalDate day=range.start.plusDays(i);
            long value=daily.getOrDefault(day,0L);
            float center=(i+0.5f)*column;
            float height=peak==0?density:Math.max(density,(float)(bottom*((double)value/peak)));
            paint.setColor(value==0?track:ink);
            if(i!=selected && value>0) paint.setAlpha(115);
            canvas.drawRoundRect(center-10*density,bottom-height,center+10*density,bottom,
                2*density,2*density,paint);
            paint.setColor(ink);
            String text=label.format(day);
            float scale=Math.min(1f,(column-4*density)/paint.measureText(text));
            if(i==selected) canvas.drawRect(center-10*density,bottom+2*density,center+10*density,bottom+4*density,paint);
            paint.setTextScaleX(scale);
            canvas.drawText(text,center,bottom+8*density-paint.ascent(),paint);
            paint.setTextScaleX(1);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int index=(int)(event.getX()/column);
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: pressed=index; break;
            case MotionEvent.ACTION_CANCEL: pressed=-1; break;
            case MotionEvent.ACTION_UP:
                if(index==pressed && index>=0 && index<range.count()) performClick();
                pressed=-1;
                break;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        if(pressed>=0 && pressed<range.count()) onDay.accept(range.start.plusDays(pressed));
        return true;
    }

    @Override public boolean onKeyDown(int code,KeyEvent event) {
        if(code!=KeyEvent.KEYCODE_DPAD_LEFT && code!=KeyEvent.KEYCODE_DPAD_RIGHT)
            return super.onKeyDown(code,event);
        int next=selected+(code==KeyEvent.KEYCODE_DPAD_LEFT?-1:1);
        if(next<0 || next>=range.count()) return false;
        onDay.accept(range.start.plusDays(next));
        requestRectangleOnScreen(new Rect(next*column,0,(next+1)*column,getHeight()));
        return true;
    }
}
