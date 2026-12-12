package in.chittesh.expenses;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

// Standalone platform test. No ledger, permissions, or AndroidX runner required.
public final class ThemeSwitchInstrumentation extends Instrumentation {
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        runOnMainSync(()->{
            try {
                checkSwitch(true);
                checkSwitch(false);
                result.putString("stream","PASS: touch dispatch and checked state in both directions");
            } catch(AssertionError | RuntimeException failure) {
                result.putString("error",failure.toString());
            }
        });
        finish(result.containsKey("error")?Activity.RESULT_CANCELED:Activity.RESULT_OK,result);
    }

    private void checkSwitch(boolean dark) {
        ThemeSwitch control=new ThemeSwitch(getTargetContext());
        control.bind(dark,0xff171717,0xffffffff,0xff333333,0xff777777);
        int width=Math.round(300*control.getResources().getDisplayMetrics().density);
        control.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        control.layout(0,0,width,control.getMeasuredHeight());
        int[] notifications={0};
        control.setOnCheckedChangeListener((v,checked)->notifications[0]++);
        long now=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_CANCEL}) {
            MotionEvent event=MotionEvent.obtain(now,now,action,width*0.92f,control.getHeight()/2f,0);
            try {
                if(!control.dispatchTouchEvent(event)) throw new AssertionError("Switch ignored touch");
            } finally { event.recycle(); }
        }
        if(notifications[0]!=0 || control.isChecked()!=dark) throw new AssertionError("Cancel toggled");
        for(int i=1;i<=6;i++) {
            control.performClick();
            if(notifications[0]!=i || control.isChecked()!=(i%2==0?dark:!dark))
                throw new AssertionError("Expected one toggle per click");
        }
    }
}
