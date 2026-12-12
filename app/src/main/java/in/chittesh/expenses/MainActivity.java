package in.chittesh.expenses;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;

public class MainActivity extends Activity {
    private static final String[] TABS={"Home","History","Add","Analytics","Settings"};
    private int outline;
    private boolean dark;
    private String query="";
    private boolean animateSelection;
    private int trendScroll=-1;
    private LocalDate trendSelection;
    private static final java.util.concurrent.atomic.AtomicBoolean writingWorkbook=
        new java.util.concurrent.atomic.AtomicBoolean();
    private boolean returningToSettings;
    private final int[] positions=new int[5];
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH);
    private final int[] periods={2,4,0,2};
    private final LocalDate[] starts=new LocalDate[4], ends=new LocalDate[4];
    private Ledger data;
    private Store store;
    private LinearLayout page;
    private ScrollView scroll;
    private TextView greeting;
    private int ink,muted,paper,surface,green,red,tab,type,methodFilter,method=-1;
    private String draft="",description="",category="";
    private LocalDate date;
    private LocalTime time;
    private boolean receipt;
    private List<Ledger.Entry> export;
    private boolean submitting;
    private boolean focusAmount;
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results) {
        super.onRequestPermissionsResult(request,names,results);
        if(tab==4 && data!=null) render();
    }
    private LocalDate shownDay;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable clock=new Runnable() {
        public void run() {
            if(data==null) return;
            if(!LocalDate.now().equals(shownDay)) { resetTrend(); render(); }
            if(greeting!=null) greeting.setText(Ledger.greeting(LocalTime.now().getHour()));
            checkSip();
            handler.postDelayed(this,30000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Object pending=getLastNonConfigurationInstance();
        if(pending instanceof ExportState) export=((ExportState)pending).rows;
        store=new Store(getFilesDir().toPath());
        try { data=store.read(); }
        catch(Exception failure) {
            new AlertDialog.Builder(this).setTitle("Couldn’t open your ledger")
                .setMessage("Your file is preserved. Try opening it again.")
                .setPositiveButton("Retry",(d,w)->recreate()).setNegativeButton("Close",(d,w)->finish())
                .setCancelable(false).show();
            return;
        }
        if(state!=null) {
            trendScroll=state.getInt("trendScroll",-1);
            trendSelection=(LocalDate)state.getSerializable("trendSelection");
            positions[4]=state.getInt("settingsPosition");
            query=state.getString("query","");
            tab=state.getInt("tab");
            method=state.getInt("method");
            receipt=state.getBoolean("receipt");
            draft=state.getString("draft","");
            description=state.getString("description","");
            category=state.getString("category","");
            date=(LocalDate)state.getSerializable("date");
            time=(LocalTime)state.getSerializable("time");
            type=state.getInt("type");
            methodFilter=state.getInt("filter");
            for(int i=0;i<4;i++) {
                periods[i]=state.getInt("p"+i);
                starts[i]=(LocalDate)state.getSerializable("s"+i);
                ends[i]=(LocalDate)state.getSerializable("e"+i);
            }
        }
        boolean systemDark=
            (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        dark=Ledger.resolvedTheme(data.theme,systemDark)==2;
        if(data.theme==0) {
            data.theme=dark?2:1;
            if(!save()) toast("Couldn’t store appearance. Try again in Settings.");
        }
        outline=dark?0xff333333:0xffe5e5e5;
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        ink=dark?0xfffafafa:0xff171717;
        muted=dark?0xffa3a3a3:0xff6c6c6c;
        paper=dark?0xff121212:Color.WHITE;
        surface=dark?0xff1e1e1e:0xfff5f5f5;
        green=dark?0xff4ade80:0xff147638;
        red=dark?0xfff87171:0xffb91c1c;
        getWindow().setStatusBarColor(paper);
        getWindow().setNavigationBarColor(paper);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("trendScroll",trendScroll);
        out.putSerializable("trendSelection",trendSelection);
        out.putInt("settingsPosition",tab==4 && scroll!=null?scroll.getScrollY():positions[4]);
        out.putString("query",query);
        out.putInt("tab",tab);
        out.putInt("method",method);
        out.putBoolean("receipt",receipt);
        out.putString("draft",draft);
        out.putString("description",description);
        out.putString("category",category);
        out.putSerializable("date",date);
        out.putSerializable("time",time);
        out.putInt("type",type);
        out.putInt("filter",methodFilter);
        for(int i=0;i<4;i++) {
            out.putInt("p"+i,periods[i]);
            out.putSerializable("s"+i,starts[i]);
            out.putSerializable("e"+i,ends[i]);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if(returningToSettings && data!=null && tab==4) render();
        returningToSettings=false;
        clock.run();
        if(data!=null) {
            Reminder.schedule(this);
            if(LocalDate.now(Ledger.INDIA).getDayOfMonth()==3) {
                Context app=getApplicationContext();
                new Thread(()->Reminder.deliverIfDue(app)).start();
            }
            if(Build.VERSION.SDK_INT>=33 && !getPreferences(0).getBoolean("asked",false)
                    && !getSystemService(NotificationManager.class).areNotificationsEnabled()
                    && LocalDate.now(Ledger.INDIA).getDayOfMonth()!=3) {
                getPreferences(0).edit().putBoolean("asked",true).apply();
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},9);
            }
        }
    }
    @Override protected void onPause() {
        handler.removeCallbacks(clock);
        if(tab==4 && scroll!=null) {
            positions[4]=scroll.getScrollY();
            returningToSettings=true;
        }
        super.onPause();
    }

    private void checkSip() {
        LocalDate today=LocalDate.now(Ledger.INDIA);
        if(!data.reminderDue(today) || isFinishing() || isDestroyed()) return;
        data.reminded=today.toString();
        if(save()) new AlertDialog.Builder(this).setTitle(Reminder.TITLE).setMessage(data.sip())
            .setPositiveButton("Got it",null).show();
    }

    private boolean save() {
        try { store.save(data); return true; }
        catch(IOException failure) {
            try { data=store.read(); }
            catch(IOException unreadable) { recreate(); return false; }
            toast("Couldn’t save. Check your storage and try again.");
            return false;
        }
    }

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable result=new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(dp(radius));
        return result;
    }

    private LinearLayout box(LinearLayout parent,boolean horizontal) {
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null) parent.addView(layout,new LinearLayout.LayoutParams(-1,-2));
        return layout;
    }
    private void weight(View view) { view.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1)); }
    private void gap(LinearLayout parent,int height) { parent.addView(new Space(this),1,dp(height)); }
    private LinearLayout card() {
        gap(page,16);
        return panel(page);
    }
    private LinearLayout panel(LinearLayout parent) {
        LinearLayout panel=box(parent,false);
        panel.setBackground(shape(surface,12));
        panel.setPadding(dp(16),dp(16),dp(16),dp(16));
        return panel;
    }
    private TextView text(LinearLayout parent,String label,int size,int color,boolean strong) {
        TextView view=new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(strong?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        view.setFontFeatureSettings("tnum");
        view.setPadding(0,dp(3),0,dp(3));
        parent.addView(view);
        return view;
    }
    private TextView action(LinearLayout parent,String label,boolean active,Runnable click) {
        TextView button=text(parent,label,14,active?paper:ink,true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(8),dp(10),dp(8),dp(10));
        button.setMinHeight(dp(48));
        button.setMinWidth(dp(48));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40888888),shape(active?ink:Color.TRANSPARENT,24),null));
        button.setOnClickListener(v->click.run());
        button.setFocusable(true);
        if(parent.getOrientation()==LinearLayout.VERTICAL) button.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        return button;
    }

    private void title(LinearLayout parent,String name) {
        text(parent,name,16,ink,true);
    }

    private void pair(LinearLayout parent,String label,String value,int color) {
        LinearLayout row=box(parent,true);
        weight(text(row,label,16,muted,false));
        TextView amount=text(row,value,16,color,false);
        amount.setMaxWidth(dp(Math.max(124,getResources().getConfiguration().screenWidthDp/2)));
        amount.setGravity(Gravity.END);
    }

    private void outline(TextView button,boolean chip,boolean selected) {
        GradientDrawable bg=shape(selected?outline:Color.TRANSPARENT,chip?8:24);
        if(!selected) bg.setStroke(dp(1),muted);
        InsetDrawable inset=new InsetDrawable(bg,0,dp(chip?7:4),0,dp(chip?7:4));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x28888888),inset,null));
        button.setPadding(dp(chip?14:22),dp(10),dp(chip?14:22),dp(10));
        button.setSelected(selected);
    }

    private void choices(String[] names,int selected,IntConsumer choose) {
        HorizontalScrollView strip=new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        page.addView(strip,-1,-2);
        LinearLayout row=box(null,true);
        strip.addView(row);
        for(int i=0;i<names.length;i++) {
            int index=i;
            if(i>0) row.addView(new Space(this),dp(8),1);
            TextView chip=action(row,names[i],false,()->choose.accept(index));
            outline(chip,true,i==selected);
            if(i==selected) strip.post(()->strip.scrollTo(Math.max(0,chip.getRight()-strip.getWidth()),0));
        }
    }

    private void dropdown(LinearLayout parent,String label,String[] names,IntConsumer choose) {
        TextView button=action(parent,label,false,()->{});
        button.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        outline(button,false,false);
        button.setOnClickListener(v->{
            PopupMenu menu=new PopupMenu(this,v);
            for(int i=0;i<names.length;i++) menu.getMenu().add(0,i,i,names[i]);
            menu.setOnMenuItemClickListener(item->{choose.accept(item.getItemId());return true;});
            menu.show();
        });
    }

    private void navigate(int next) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(page.getWindowToken(),0);
        if(tab==next) { scroll.smoothScrollTo(0,0); return; }
        animateSelection=true;
        positions[tab]=scroll.getScrollY();
        focusAmount=next==2 && draft.isEmpty() && tab!=2;
        tab=next;
        render();
    }
    @Override public void onBackPressed() {
        if(tab!=0) navigate(0);
        else super.onBackPressed();
    }
    private void render() {
        if(isDestroyed() || isFinishing()) return;
        shownDay=LocalDate.now();
        LinearLayout root=box(null,false);
        root.setBackgroundColor(paper);
        if(Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        scroll=new ScrollView(this);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        page=box(null,false);
        page.setPadding(dp(20),dp(20),dp(20),dp(28));
        scroll.addView(page);
        greeting=null;
        if(tab==0) greeting=text(page,Ledger.greeting(LocalTime.now().getHour()),28,ink,false);
        else text(page,tab==1?"Transactions":tab==2?"Add Transaction":TABS[tab],28,ink,false);

        switch(tab) {
            case 0: dashboard(); break;
            case 1: history(); break;
            case 2: add(); break;
            case 3: dashboard(); break;
            case 4: settings(); break;
        }
        LinearLayout nav=box(root,true);
        nav.setMinimumHeight(dp(80));
        nav.setBackgroundColor(surface);
        nav.setPadding(0,dp(6),0,dp(6));
        nav.setBaselineAligned(false);
        int[] icons={R.drawable.home,R.drawable.history,R.drawable.plus,R.drawable.analytics,R.drawable.settings};
        for(int i=0;i<TABS.length;i++) {
            int index=i;
            LinearLayout item=box(nav,false);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            weight(item);
            item.setMinimumHeight(dp(68));
            item.setSelected(i==tab);
            item.setFocusable(true);
            item.setContentDescription(TABS[i]);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24888888),null,shape(ink,24)));
            item.setOnClickListener(v->navigate(index));

            FrameLayout slot=new FrameLayout(this);
            item.addView(slot,-1,dp(44));
            ImageView image=new ImageView(this);
            image.setImageResource(icons[i]);
            image.setScaleType(ImageView.ScaleType.CENTER);
            image.setColorFilter(i==2?paper:i==tab?ink:muted);
            image.setBackground(shape(i==2?ink:i==tab?outline:Color.TRANSPARENT,24));
            slot.addView(image,new FrameLayout.LayoutParams(dp(i==2?42:64),dp(i==2?42:32),Gravity.CENTER));
            if(animateSelection && i==tab) {
                image.setScaleX(0.85f);
                image.animate().scaleX(1).setDuration(150).start();
            }
            TextView caption=text(item,TABS[i],12,i==tab?ink:muted,true);
            caption.setGravity(Gravity.CENTER);
            caption.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            caption.setIncludeFontPadding(false);
            caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        animateSelection=false;
        setContentView(root);
        ScrollView current=scroll;
        int offset=positions[tab];
        if(offset>0) current.post(()->current.scrollTo(0,offset));
    }

    private String money(long paise) { return Money.format(paise); }

    private void pickDate(LocalDate initial,Consumer<LocalDate> done) {
        DatePickerDialog picker=new DatePickerDialog(this,(v,y,m,d)->done.accept(LocalDate.of(y,m+1,d)),
            initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }
    private void period(LinearLayout parent) {
        dropdown(parent,"Period: "+Ledger.PERIODS[periods[tab]],Ledger.PERIODS,i->{
            if(i==5) customRange();
            else {
                periods[tab]=i;
                if(tab==3) resetTrend();
                positions[tab]=0;
                render();
            }
        });
        if(periods[tab]==5) text(parent,DATE.format(starts[tab])+" – "+DATE.format(ends[tab]),14,ink,false);
    }

    private void customRange() {
        LocalDate[] range={starts[tab]==null?shownDay:starts[tab],ends[tab]==null?shownDay:ends[tab]};
        LinearLayout content=box(null,false);
        content.setPadding(dp(24),dp(8),dp(24),dp(8));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Custom date range").setView(content)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{
                starts[tab]=range[0]; ends[tab]=range[1]; periods[tab]=5;
                if(tab==3) resetTrend();
                positions[tab]=0;
                render();
            }).create();
        TextView[] buttons=new TextView[2];
        for(int i=0;i<2;i++) buttons[i]=action(content,"",false,()->{});
        TextView error=text(content,"End date must follow the start date.",14,red,false);
        dialog.show();
        Runnable update=()->{
            buttons[0].setText(getString(R.string.start_date,DATE.format(range[0])));
            buttons[1].setText(getString(R.string.end_date,DATE.format(range[1])));
            boolean invalid=range[1].isBefore(range[0]);
            error.setVisibility(invalid?View.VISIBLE:View.GONE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!invalid);
        };
        for(int i=0;i<2;i++) {
            int index=i;
            outline(buttons[i],false,false);
            buttons[i].setOnClickListener(v->pickDate(range[index],day->{range[index]=day;update.run();}));
        }
        update.run();
    }

    private List<Ledger.Entry> periodEntries() {
        List<Ledger.Entry> result=new ArrayList<>();
        for(Ledger.Entry entry:data.entries) {
            if(Ledger.includes(periods[tab],entry.time.toLocalDate(),shownDay,starts[tab],ends[tab])) result.add(entry);
        }
        return result;
    }

    private void dashboard() {
        Spending summary=new Spending(periodEntries());
        if(tab==3) { gap(page,12); period(page); }
        LinearLayout hero=card();
        title(hero,"Total expenditure");
        text(hero,money(summary.spent),32,ink,false);
        if(tab==0) {
            period(hero);
            gap(page,16);
            LinearLayout row=box(page,true);
            for(int i=0;i<2;i++) {
                int method=i;
                if(i>0) row.addView(new Space(this),dp(12),1);
                LinearLayout balance=panel(row);
                weight(balance);
                text(balance,Ledger.METHODS[i]+" Balance",14,ink,true);
                Long amount=data.balance(i);
                if(amount==null) action(balance,"Set starting balance",false,()->balance(method,false));
                else text(balance,money(amount),16,ink,true);
            }
            LinearLayout methods=card();
            title(methods,"Spending by payment method");
            for(int i=0;i<2;i++) {
                pair(methods,Ledger.METHODS[i],money(summary.byMethod[i]),ink);
                progress(methods,summary.byMethod[i],summary.spent);
            }
        } else {
            ringChart("Payment methods",Ledger.METHODS,summary.byMethod,summary.spent,false);
            trend(summary);
            List<String> names=new ArrayList<>(summary.categories.keySet());
            names.sort((a,b)->Long.compare(summary.categories.get(b),summary.categories.get(a)));
            long[] amounts=new long[names.size()];
            for(int i=0;i<amounts.length;i++) amounts[i]=summary.categories.get(names.get(i));
            ringChart("Spending by category",names.toArray(new String[0]),amounts,summary.spent,true);
        }
        activitySummary(summary,0);
        if(tab==3) activitySummary(summary,1);
        else {
            gap(page,16);
            LinearLayout row=box(page,true);
            weight(text(row,"Recent transactions",16,ink,true));
            action(row,"View all",false,()->{query="";type=methodFilter=0;periods[1]=4;positions[1]=0;navigate(1);});
            if(data.entries.isEmpty()) text(page,"Your recent transactions will appear here.",16,ink,false);
            for(int i=0;i<Math.min(5,data.entries.size());i++) transaction(page,data.entries.get(i),true);
        }
    }

    private void activitySummary(Spending summary,int method) {
        LinearLayout panel=card();
        String name=Ledger.METHODS[method];
        title(panel,name+(tab==0?" activity":" summary"));
        pair(panel,"Money received","+"+money(summary.receivedFor(method)),green);
        pair(panel,"Money spent","-"+money(summary.byMethod[method]),red);
        if(tab==0) return;
        long net=summary.net(method);
        pair(panel,"Net "+name+" activity",(net>0?"+":"")+money(net),ink);
        if(method==0) text(panel,"Net UPI activity reflects recorded payments only. Check your bank for your actual balance.",12,muted,false);
        else text(panel,"Net Cash activity reflects recorded transactions for this period only.",12,muted,false);
    }

    private String percent(long amount,long total) {
        if(amount>0 && amount/(double)total<0.001) return "<0.1%";
        java.text.NumberFormat format=java.text.NumberFormat.getPercentInstance(Locale.ENGLISH);
        format.setMaximumFractionDigits(1);
        return format.format(total==0?0:amount/(double)total);
    }

    private void progress(LinearLayout parent,long value,long total) {
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setProgressDrawable(new android.graphics.drawable.ClipDrawable(shape(ink,2),Gravity.START,ClipDrawable.HORIZONTAL));
        bar.setBackground(shape(outline,2));
        bar.setMax(10000);
        bar.setProgress(total==0?0:(int)Math.round(10000.0*value/total));
        parent.addView(bar,-1,dp(4));
        gap(parent,8);
    }
    private void ringChart(String heading,String[] names,long[] values,long total,boolean categories) {
        LinearLayout panel=card();
        title(panel,heading);
        if(categories && total==0) {
            text(panel,"No expenditure in this period.",16,ink,false);
            return;
        }
        int[] shades=new int[names.length];
        for(int i=0;i<names.length;i++) {
            if(categories) {
                float hue=(float)((211+i*137.508)%360);
                shades[i]=Color.HSVToColor(new float[]{hue,dark?0.51f:0.7f,dark?0.96f:0.64f});
            } else shades[i]=dark?(i==0?0xfff5f5f5:0xffababab):(i==0?0xff262626:0xff666666);
        }
        FrameLayout frame=new FrameLayout(this);
        panel.addView(frame,-1,dp(228));
        RingView ring=new RingView(this);
        frame.addView(ring,new FrameLayout.LayoutParams(dp(212),dp(212),Gravity.CENTER));
        LinearLayout center=box(null,false);
        center.setGravity(Gravity.CENTER);
        frame.addView(center,new FrameLayout.LayoutParams(dp(144),dp(94),Gravity.CENTER));
        TextView label=text(center,"",12,ink,true);
        TextView amount=text(center,"",16,ink,true);
        for(TextView line:new TextView[]{label,amount}) {
            line.setGravity(Gravity.CENTER);
            line.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            line.setIncludeFontPadding(false);
            line.setPadding(0,0,0,0);
            line.setMaxLines(2);
            line.setEllipsize(TextUtils.TruncateAt.END);
            line.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(line==label?38:48)));
            line.setGravity(Gravity.CENTER_HORIZONTAL|(line==label?Gravity.BOTTOM:Gravity.TOP));
        }
        amount.setAutoSizeTextTypeUniformWithConfiguration(9,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        if(total==0) text(panel,"No expenditure in this period.",16,ink,false);
        LinearLayout[] legends=new LinearLayout[names.length];
        IntConsumer choose=index->{
            int previous=ring.active;
            if(previous>=0) legends[previous].setSelected(false);
            ring.active=previous==index?-1:index;
            int selected=ring.active;
            if(selected>=0) legends[selected].setSelected(true);
            label.setText(selected<0?"Total":names[selected]);
            amount.setText(money(selected<0?total:values[selected]));
            ring.invalidate();
        };
        ring.bind(values,total,shades,outline,choose);
        for(int i=0;i<names.length;i++) {
            int index=i;
            LinearLayout row=legends[i]=box(panel,true);
            row.setPadding(0,dp(10),0,dp(10));
            row.setMinimumHeight(dp(48));
            View dot=new View(this);
            dot.setBackground(shape(shades[i],6));
            row.addView(dot,dp(12),dp(12));
            row.addView(new Space(this),dp(10),1);
            weight(text(row,names[i],16,ink,false));
            LinearLayout right=box(row,false);
            right.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            right.setGravity(Gravity.END);
            TextView value=text(right,money(values[i]),16,ink,false);
            value.setMaxWidth(dp(Math.max(100,(getResources().getConfiguration().screenWidthDp-94)/2)));
            value.setGravity(Gravity.END);
            text(right,percent(values[i],total),12,ink,false);
            row.setFocusable(true);
            row.setContentDescription(names[i]+", "+money(values[i])+", "+percent(values[i],total));
            StateListDrawable background=new StateListDrawable();
            background.addState(new int[]{android.R.attr.state_selected},shape(outline,8));
            background.addState(new int[]{},shape(Color.TRANSPARENT,8));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30888888),background,null));
            row.setOnClickListener(v->choose.accept(index));
        }
        choose.accept(-1);
    }

    private void resetTrend() {
        trendScroll=-1;
        trendSelection=null;
    }

    private void trend(Spending summary) {
        LinearLayout card=card();
        title(card,"Spending trend");
        Spending.Range range=summary.range(periods[3],shownDay,starts[3],ends[3]);
        long peak=summary.daily.getOrDefault(range.focus,0L);
        if(peak==0) text(card,"No expenditure in this period.",16,ink,false);
        LinearLayout readout=box(card,true);
        TextView name=text(readout,"",16,muted,false);
        weight(name);
        TextView amount=text(readout,"",16,ink,false);
        amount.setMaxWidth(dp(165));
        HorizontalScrollView viewport=new HorizontalScrollView(this);
        viewport.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        card.addView(viewport,-1,-2);
        DayBars bars=new DayBars(this);
        int width=dp(range.count()==7?48:54);
        bars.bind(range,summary.daily,width,ink,outline,peak,periods[3]==1);
        viewport.addView(bars,-2,-2);
        Consumer<LocalDate> select=day->{
            trendSelection=day;
            name.setText(DATE.format(day));
            amount.setText(money(summary.daily.getOrDefault(day,0L)));
            bars.select(day,DATE.format(day)+", "+amount.getText());
        };
        bars.onDay=select;
        if(trendSelection==null || trendSelection.isBefore(range.start) || trendSelection.isAfter(range.end))
            trendSelection=range.focus;
        select.accept(trendSelection);
        viewport.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob) {
                if(r<=l || bars.getWidth()==0) return;
                viewport.removeOnLayoutChangeListener(this);
                int target=trendScroll>=0?trendScroll:
                    Spending.scrollOffset(range.index(range.focus),width,range.count(),r-l);
                viewport.scrollTo(target,0);
                viewport.setOnScrollChangeListener((view,x,y,oldX,oldY)->{
                    if(view.isAttachedToWindow()) {
                        trendScroll=x;
                        bars.invalidate();
                    }
                });
            }
        });
    }

    private void transaction(LinearLayout parent,Ledger.Entry entry,boolean showDate) {
        LinearLayout row=box(parent,true);
        row.setPadding(0,dp(12),0,dp(12));
        ImageView icon=new ImageView(this);
        icon.setImageResource(entry.method==0?R.drawable.upi:R.drawable.cash);
        icon.setColorFilter(ink);
        row.addView(icon,dp(24),dp(24));
        row.addView(new Space(this),dp(12),1);
        LinearLayout details=box(row,false);
        weight(details);
        text(details,entry.label.isEmpty()?Ledger.METHODS[entry.method]+" payment received":entry.label,16,ink,false);
        String day=showDate?DATE.format(entry.time)+" ":"";
        text(details,Ledger.METHODS[entry.method]+" / "+day+TIME.format(entry.time),12,muted,false);
        row.addView(new Space(this),dp(12),1);
        boolean incoming=entry.amount>0;
        TextView value=text(row,(incoming?"+":"-")+money(Math.abs(entry.amount)),14,incoming?green:red,true);
        value.setMaxWidth(dp(getResources().getConfiguration().screenWidthDp/3));
        value.setGravity(Gravity.END);
        if(!showDate) {
            row.setFocusable(true);
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30888888),null,shape(ink,8)));
            row.setOnClickListener(v->details(entry));
        }
    }

    private void details(Ledger.Entry entry) {
        LinearLayout panel=box(null,false);
        panel.setPadding(dp(24),dp(12),dp(24),dp(8));
        pair(panel,"Amount",money(Math.abs(entry.amount)),ink);
        pair(panel,"Purpose",entry.label.isEmpty()?"—":entry.label,ink);
        pair(panel,"Type",entry.amount<0?"Expense":"Received",ink);
        pair(panel,"Payment",Ledger.METHODS[entry.method],ink);
        pair(panel,"Date",DATE.format(entry.time),ink);
        pair(panel,"Time",TIME.format(entry.time),ink);
        ScrollView container=new ScrollView(this);
        container.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Transaction details").setView(container)
            .setPositiveButton("Close",null).setNegativeButton("Delete",(d,w)->
                new AlertDialog.Builder(this).setTitle("Delete transaction?")
                    .setMessage("This permanently removes the record. Your balance changes only if the transaction follows the latest balance setting.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Delete",(confirm,which)->{
                        data.entries.remove(entry);
                        resetTrend();
                        if(save()) toast("Transaction deleted");
                        render();
                    }).show()).show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(red);
    }

    private void history() {
        LinearLayout results=box(null,false);
        List<Ledger.Entry> period=periodEntries();
        Runnable refresh=()->{
            results.removeAllViews();
            List<Ledger.Entry> matches=Spending.filter(period,type,methodFilter,query);
            Spending summary=new Spending(matches);
            LinearLayout totals=panel(results);
            pair(totals,"Total spent",money(summary.spent),ink);
            pair(totals,"Total received",money(summary.received),ink);
            pair(totals,"Matching transactions",Integer.toString(matches.size()),ink);
            gap(results,8);
            if(matches.isEmpty()) {
                title(results,"No transactions found");
                text(results,"Try a different search or change the filters.",16,ink,false);
            } else more(results,matches,summary,0);
        };
        EditText search=field("Search by purpose...",query,false,s->{
            query=s;
            handler.removeCallbacks(refresh);
            handler.postDelayed(refresh,140);
        });
        outlinedField("Search",search);
        gap(page,8);
        choices(new String[]{"All","Expenses","Received"},type,i->{type=i;positions[1]=0;render();});
        period(page);
        String[] methods={"All","UPI","Cash"};
        dropdown(page,"Payment: "+methods[methodFilter],methods,i->{methodFilter=i;positions[1]=0;render();});
        gap(page,8);
        page.addView(results,-1,-2);
        refresh.run();
        gap(page,16);
        TextView button=action(page,"Export period to Excel",true,this::exportPeriod);
        button.setContentDescription("Export all payment methods and types for the selected period to Excel");
        button.setEnabled(!period.isEmpty());
        if(period.isEmpty()) {
            button.setAlpha(0.5f);
            text(page,"No transactions in the selected period to export.",14,muted,false);
        }
    }

    private void more(LinearLayout parent,List<Ledger.Entry> entries,Spending summary,int start) {
        int end=Math.min(start+40,entries.size());
        for(int i=start;i<end;i++) {
            Ledger.Entry e=entries.get(i);
            LocalDate day=e.time.toLocalDate();
            if(i==0 || !day.equals(entries.get(i-1).time.toLocalDate())) {
                gap(parent,8);
                pair(parent,DATE.format(day),money(summary.daily.getOrDefault(day,0L)),ink);
            }
            transaction(parent,e,false);
        }
        if(end<entries.size()) action(parent,"Show more",false,()->{
            parent.removeViewAt(parent.getChildCount()-1);
            more(parent,entries,summary,end);
        });
    }

    private static final class ExportState {
        final List<Ledger.Entry> rows;
        ExportState(List<Ledger.Entry> rows) { this.rows=rows; }
    }

    @Override public Object onRetainNonConfigurationInstance() {
        return export==null?null:new ExportState(export);
    }

    private void exportPeriod() {
        if(writingWorkbook.get() || export!=null) return;
        export=periodEntries();
        if(export.isEmpty()) { export=null;toast("No transactions in this period.");return; }
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .putExtra(Intent.EXTRA_TITLE,"Transactions-"+shownDay+".xlsx");
        try { startActivityForResult(intent,1); }
        catch(ActivityNotFoundException | SecurityException error) { export=null;toast("No document picker available."); }
    }

    @Override protected void onActivityResult(int request,int result,Intent intent) {
        super.onActivityResult(request,result,intent);
        if(request!=1) return;
        List<Ledger.Entry> snapshot=export;
        export=null;
        if(result!=RESULT_OK || intent==null || data==null) return;
        if(intent.getData()==null || !"content".equals(intent.getData().getScheme())) {
            toast("Choose a document provider to save the workbook.");
            return;
        }
        if(snapshot==null) { toast("Export interrupted. Please choose Export again.");return; }
        if(!writingWorkbook.compareAndSet(false,true)) return;
        new Thread(()->{
            try {
                OutputStream out=getContentResolver().openOutputStream(intent.getData(),"wt");
                if(out==null) throw new IOException();
                Workbook.write(out,snapshot);
                runOnUiThread(()->toast("Excel file saved"));
            } catch(IOException | RuntimeException failure) {
                runOnUiThread(()->toast("Export failed. Choose another location."));
            } finally { writingWorkbook.set(false); }
        }).start();
    }

    private EditText field(String hint,String value,boolean number,Consumer<String> change) {
        EditText input=new EditText(this);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setHint(hint);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setSingleLine();
        input.setTextSize(number?28:16);
        input.setMinHeight(dp(54));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(number?14:180)});
        if(number) input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(value);
        input.setSelection(input.length());
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { change.accept(s.toString()); }
            public void afterTextChanged(Editable s) {}
        });
        return input;
    }
    private void dialog(String title,EditText input,Predicate<String> commit) {
        LinearLayout container=box(null,false);
        container.setPadding(dp(24),dp(8),dp(24),dp(8));
        container.addView(input,-1,-2);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title)
            .setView(container).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(commit.test(input.getText().toString().trim())) dialog.dismiss();
        });
    }
    private void balance(int index,boolean resume) {
        String current=data.cutoff[index]==null?"":Money.decimal(data.balance(index));
        EditText input=field("₹0.00",current.startsWith("-")?"":current,true,s->{});
        input.selectAll();
        String title=Ledger.METHODS[index]+(data.cutoff[index]==null?" starting balance":" corrected balance");
        dialog(title,input,value->{
            try { data.set(index,Ledger.parse(value),LocalDateTime.now()); }
            catch(IllegalArgumentException error) { input.setError("Enter an amount with up to two decimal places."); return false; }
            if(!save()) return false;
            if(resume) submit();
            else render();
            return true;
        });
    }
    private void newCategory() {
        EditText input=field("Category name","",false,s->{});
        dialog("New category",input,value->{
            if(value.isEmpty() || value.length()>40) { input.setError("Use 1 to 40 characters."); return false; }
            for(String existing:data.categories) if(existing.equalsIgnoreCase(value)) {
                input.setError("This category already exists."); return false;
            }
            data.categories.add(value);
            if(!save()) return false;
            if(tab==2) category=value;
            render();
            return true;
        });
    }

    private void outlinedField(String label,EditText input) {
        FrameLayout wrapper=new FrameLayout(this);
        page.addView(wrapper,-1,-2);
        GradientDrawable edge=shape(Color.TRANSPARENT,4);
        edge.setStroke(dp(1),muted);
        input.setBackground(edge);
        input.setPadding(dp(16),dp(14),dp(16),dp(10));
        input.setId(View.generateViewId());
        input.setMinHeight(dp(56));
        FrameLayout.LayoutParams body=new FrameLayout.LayoutParams(-1,-2);
        body.topMargin=dp(10);
        wrapper.addView(input,body);
        TextView caption=new TextView(this);
        caption.setLabelFor(input.getId());
        caption.setText(label);
        caption.setTextColor(muted);
        caption.setBackgroundColor(paper);
        caption.setPadding(dp(4),0,dp(4),0);
        caption.setTextSize(12);
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(-2,-2);
        params.leftMargin=dp(12);
        wrapper.addView(caption,params);
        input.setOnFocusChangeListener((v,focused)->{
            if(!focused && !submitting && tab==2 && input.isAttachedToWindow() && input.getInputType()==(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL)) {
                try { input.setText(Money.decimal(Ledger.parse(input.getText().toString()))); }
                catch(IllegalArgumentException ignored) { /* Keep incomplete input editable. */ }
            }
            edge.setStroke(dp(focused?2:1),focused?ink:muted);
            caption.setTextColor(focused?ink:muted);
        });
    }

    private void add() {
        gap(page,16);
        choices(new String[]{"Expense","Money Received"},receipt?1:0,i->{receipt=i==1;render();});
        gap(page,10);
        TextView error=new TextView(this);
        error.setTextColor(red);
        error.setTextSize(12);
        error.setText(R.string.invalid_amount);
        error.setVisibility(View.GONE);
        EditText amount=field("₹0.00",draft,true,s->{
            draft=s;
            try { error.setVisibility(s.isEmpty() || Ledger.parse(s)>0?View.GONE:View.VISIBLE); }
            catch(IllegalArgumentException invalid) { error.setVisibility(View.VISIBLE); }
        });
        amount.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        outlinedField("Amount (INR)",amount);
        if(focusAmount) {
            focusAmount=false;
            amount.requestFocus();
            amount.post(()->getSystemService(InputMethodManager.class).showSoftInput(amount,0));
        }
        page.addView(error);
        gap(page,12);
        if(receipt) outlinedField("Description (optional)",field("Description",description,false,s->description=s));
        else if(data.categories.isEmpty()) {
            title(page,"Purpose");
            TextView create=action(page,"+ Create your first category",false,this::newCategory);
            outline(create,false,false);
        } else {
            List<String> names=new ArrayList<>(data.categories);
            names.add("+ New category");
            dropdown(page,"Purpose: "+(category.isEmpty()?"Select category":category),names.toArray(new String[0]),i->{
                if(i==data.categories.size()) newCategory();
                else {category=names.get(i); render();}
            });
        }
        gap(page,16);
        title(page,"Payment method");
        for(int i=0;i<2;i++) {
            int index=i;
            TextView chip=action(page,Ledger.METHODS[i],false,()->{method=index;render();});
            outline(chip,true,method==i);
            chip.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            Drawable icon=getDrawable(i==0?R.drawable.upi:R.drawable.cash).mutate();
            icon.setTint(ink);
            chip.setCompoundDrawablesWithIntrinsicBounds(icon,null,null,null);
            chip.setCompoundDrawablePadding(dp(8));
        }
        if(method>=0 && data.cutoff[method]==null)
            action(page,"Set starting balance",false,()->balance(method,false));
        LinearLayout stamp=card();
        title(stamp,"Date and time");
        text(stamp,date==null?"Current date and time at save":DATE.format(date)+" / "+TIME.format(time),16,ink,false);
        LinearLayout row=box(stamp,true);
        action(row,"Change",false,()->pickDate(date==null?shownDay:date,d->{
            LocalTime t=time==null?LocalTime.now():time;
            new TimePickerDialog(this,(v,h,m)->{time=LocalTime.of(h,m);date=d;render();},
                t.getHour(),t.getMinute(),false).show();
        }));
        if(date!=null) action(row,"Reset",false,()->{time=null;date=null;render();});
        if(method>=0 && data.cutoff[method]!=null) {
            LinearLayout preview=card();
            title(preview,"Balance preview");
            TextView result=text(preview,"",16,ink,false);
            long current=data.balance(method);
            Runnable update=()->{
                try {
                    long value=Ledger.parse(draft);
                    boolean affects=date==null || LocalDateTime.of(date,time).isAfter(data.cutoff[method]);
                    long after=affects?Math.addExact(current,receipt?value:-value):current;
                    result.setText(getString(R.string.preview,money(current),money(after)));
                    result.setTextColor(after<0?red:ink);
                    preview.setVisibility(value==0?View.GONE:View.VISIBLE);
                } catch(IllegalArgumentException | ArithmeticException invalid) {
                    preview.setVisibility(View.GONE);
                }
            };
            amount.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
                public void onTextChanged(CharSequence s,int start,int before,int count) {}
                public void afterTextChanged(Editable s) { update.run(); }
            });
            update.run();
        }
        gap(page,16);
        action(page,"Save Transaction",true,this::submit);
    }
    private void submit() {
        if(submitting) return;
        long amount;
        try { amount=Ledger.parse(draft); }
        catch(IllegalArgumentException error) { toast("Enter an amount with up to two decimal places."); return; }
        if(amount==0) { toast("Amount must be greater than zero."); return; }
        if(!receipt && !data.categories.contains(category)) { toast("Choose a category."); return; }
        if(method<0) { toast("Choose Cash or UPI."); return; }
        LocalDateTime now=LocalDateTime.now();
        LocalDateTime chosen=null;
        if(date!=null || time!=null) {
            chosen=LocalDateTime.of(date==null?now.toLocalDate():date,time==null?now.toLocalTime():time);
            if(chosen.isAfter(now)) { toast("Choose a time that has already passed."); return; }
        }
        if(data.cutoff[method]==null) { balance(method,true); return; }
        submitting=true;
        data.add(method,receipt?amount:-amount,receipt?description.trim():category,chosen,now);
        if(!save()) { submitting=false;render();return; }
        resetTrend();
        draft=description=category="";
        date=null;
        time=null;
        method=-1;
        toast("Transaction saved");
        positions[0]=positions[2]=0;
        navigate(0);
        submitting=false;
    }

    private void settings() {
        LinearLayout balances=card();
        title(balances,"Available balances");
        for(int i=0;i<2;i++) {
            int index=i;
            Long value=data.balance(i);
            pair(balances,Ledger.METHODS[i],value==null?"—":money(value),ink);
            TextView edit=action(balances,value==null?"Set starting balance":"Correct balance",false,()->balance(index,false));
            edit.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            edit.setContentDescription(edit.getText()+" · "+Ledger.METHODS[i]);
        }
        LinearLayout appearance=card();
        title(appearance,"Appearance");
        ThemeSwitch toggle=new ThemeSwitch(this);
        toggle.bind(dark,ink,paper,outline,muted);
        appearance.addView(toggle,-1,-2);
        toggle.setOnCheckedChangeListener((v,enabled)->{
            positions[4]=scroll.getScrollY();
            data.theme=enabled?2:1;
            if(save()) toggle.animateChange(()->{
                if(!isFinishing() && !isDestroyed()) recreate();
            });
            else render();
        });
        LinearLayout categories=card();
        title(categories,"Expense categories");
        if(data.categories.isEmpty()) text(categories,"No categories yet.",14,muted,false);
        for(String name:data.categories) {
            LinearLayout row=box(categories,true);
            weight(text(row,name,16,ink,false));
            TextView remove=action(row,"Remove",false,()->new AlertDialog.Builder(this).setTitle("Remove "+name+"?")
                .setMessage("Existing expenses will keep this category.").setNegativeButton("Cancel",null)
                .setPositiveButton("Remove",(d,w)->{
                    data.categories.remove(name);
                    if(save() && category.equals(name)) category="";
                    render();
                }).show());
            remove.setTextColor(red);
            remove.setContentDescription("Remove "+name);
        }
        outline(action(categories,"+ Add category",false,this::newCategory),false,false);
        LinearLayout sip=card();
        title(sip,"Monthly SIP");
        text(sip,"3rd of each month · 6:00 AM IST",15,muted,false);
        if(!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            action(sip,"Enable notifications",false,()->{
                if(Build.VERSION.SDK_INT>=33 && !getPreferences(0).getBoolean("asked",false)) {
                    getPreferences(0).edit().putBoolean("asked",true).apply();
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},9);
                } else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
            });
        }
        if(Build.VERSION.SDK_INT>=31 && !getSystemService(AlarmManager.class).canScheduleExactAlarms()) {
            text(sip,"Android may delay the reminder without exact alarm access.",14,muted,false);
            action(sip,"Allow exact reminders",false,()->startActivity(new Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        }
    }
}






