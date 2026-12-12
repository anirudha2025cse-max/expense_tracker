package in.chittesh.expenses;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.widget.CompoundButton;

// Material 3 switch geometry in a native checkable control.
final class ThemeSwitch extends CompoundButton {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private float position;
    private int track,outline,thumb;
    private ValueAnimator animation;

    public ThemeSwitch(Context context) {
        super(context);
        // The unstyled CompoundButton constructor does not enable touch clicks.
        setClickable(true);
        density=getResources().getDisplayMetrics().density;
        setButtonDrawable(null);
        setBackground(null);
        setMinHeight(Math.round(48*density));
        setPadding(0,0,Math.round(60*density),0);
        setGravity(android.view.Gravity.CENTER_VERTICAL);
        setAllCaps(false);
        setText(R.string.dark_theme);
        setTextSize(16);
    }

    void bind(boolean dark,int ink,int paper,int border,int muted) {
        setTextColor(ink);
        track=dark?ink:border;
        outline=dark?ink:muted;
        thumb=dark?paper:muted;
        position=dark?1:0;
        setChecked(dark);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Switch"; }

    void animateChange(Runnable finish) {
        if(animation!=null) return;
        animation=ValueAnimator.ofFloat(position,isChecked()?1:0);
        animation.setDuration(140);
        animation.addUpdateListener(a->{position=(float)a.getAnimatedValue();invalidate();});
        animation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                animation=null;
                finish.run();
            }
        });
        animation.start();
    }

    @Override public void toggle() {
        if(animation==null) super.toggle();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate(getWidth()-52*density,getHeight()/2f);
        canvas.scale(density,density);
        paint.setColor(outline);
        canvas.drawRoundRect(0,-16,52,16,16,16,paint);
        paint.setColor(track);
        canvas.drawRoundRect(2,-14,50,14,14,14,paint);
        float x=16+20*position;
        paint.setColor(thumb);
        if(isPressed() || isFocused()) {
            paint.setAlpha(36);
            canvas.drawCircle(x,0,20,paint);
            paint.setAlpha(255);
        }
        canvas.drawCircle(x,0,isPressed()?14:8+4*position,paint);
        canvas.restore();
    }
}
