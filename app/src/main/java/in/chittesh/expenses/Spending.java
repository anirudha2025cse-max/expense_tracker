package in.chittesh.expenses;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

final class Spending {
    final long[] byMethod=new long[2];
    final Map<String,Long> categories=new LinkedHashMap<>();
    final Map<LocalDate,Long> daily=new LinkedHashMap<>();
    long spent, received, upiReceived;
    private LocalDate earliest,latest;

    long receivedFor(int method) { return method==0?upiReceived:received-upiReceived; }
    long net(int method) { return Math.subtractExact(receivedFor(method),byMethod[method]); }

    LocalDate focusDay(LocalDate today, LocalDate start, LocalDate end) {
        LocalDate best=null;
        long peak=0;
        for(Map.Entry<LocalDate,Long> item:daily.entrySet()) {
            LocalDate day=item.getKey();
            if(day.isBefore(start) || day.isAfter(end)) continue;
            if(item.getValue()>peak || item.getValue()==peak && best!=null && day.isAfter(best)) {
                best=day;
                peak=item.getValue();
            }
        }
        if(best!=null) return best;
        return today.isBefore(start) || today.isAfter(end)?end:today;
    }

    static int scrollOffset(int index,int columnWidth,int count,int viewportWidth) {
        int centered=index*columnWidth+(columnWidth-viewportWidth)/2;
        return Math.max(0,Math.min(centered,count*columnWidth-viewportWidth));
    }

    Spending(List<Ledger.Entry> entries) {
        for(Ledger.Entry entry:entries) {
            LocalDate day=entry.time.toLocalDate();
            if(earliest==null || day.isBefore(earliest)) earliest=day;
            if(latest==null || day.isAfter(latest)) latest=day;
            if(entry.amount>0) {
                received=Math.addExact(received,entry.amount);
                if(entry.method==0) upiReceived+=entry.amount;
                continue;
            }
            long value=Math.negateExact(entry.amount);
            spent=Math.addExact(spent,value);
            byMethod[entry.method]+=value;
            categories.merge(entry.label,value,Long::sum);
            daily.merge(entry.time.toLocalDate(),value,Long::sum);
        }
    }

    static List<Ledger.Entry> filter(List<Ledger.Entry> entries,int type,int payment,String search) {
        String needle=search.trim().toLowerCase(Locale.ROOT);
        List<Ledger.Entry> matches=new ArrayList<>();
        for(Ledger.Entry e:entries) {
            if(type==1 && e.amount>0 || type==2 && e.amount<0) continue;
            if(payment!=0 && payment!=e.method+1) continue;
            if(!needle.isEmpty() && !e.label.toLowerCase(Locale.ROOT).contains(needle)) continue;
            matches.add(e);
        }
        return matches;
    }

    static final class Range {
        final LocalDate start,end,focus;
        Range(LocalDate start,LocalDate end,LocalDate focus) {
            this.start=start;
            this.end=end;
            this.focus=focus;
        }
        int count() { return Math.toIntExact(ChronoUnit.DAYS.between(start,end)+1); }
        int contentWidth(int column) { return Math.multiplyExact(count(),column); }
        int index(LocalDate day) { return Math.toIntExact(ChronoUnit.DAYS.between(start,day)); }
    }

    Range range(int period,LocalDate today,LocalDate start,LocalDate end) {
        switch(period) {
            case 0: start=end=today; break;
            case 1: start=today.minusDays(today.getDayOfWeek().getValue()%7); end=start.plusDays(6); break;
            case 2: start=today.withDayOfMonth(1); end=today.withDayOfMonth(today.lengthOfMonth()); break;
            case 3: start=today.withDayOfYear(1); end=today.withDayOfYear(today.lengthOfYear()); break;
            case 4:
                start=earliest==null || earliest.isAfter(today)?today:earliest;
                end=latest==null || latest.isBefore(today)?today:latest;
                break;
        }
        return new Range(start,end,focusDay(today,start,end));
    }

    Map<String,Long> trend(int period,LocalDate today,LocalDate start,LocalDate end) {
        Range range=range(period,today,start,end);
        start=range.start;
        end=range.end;
        Map<String,Long> result=new LinkedHashMap<>();
        long days=ChronoUnit.DAYS.between(start,end);
        boolean monthly=days>61, yearly=days>1826;
        DateTimeFormatter labels=DateTimeFormatter.ofPattern(yearly?"yyyy":monthly?
            (start.getYear()==end.getYear()?"MMM":"MMM yy"):period==1?"EEE":"d MMM",Locale.ENGLISH);
        if(yearly) start=start.withDayOfYear(1);
        else if(monthly) start=start.withDayOfMonth(1);
        for(LocalDate day=start;!day.isAfter(end); ) {
            result.put(labels.format(day),0L);
            day=yearly?day.plusYears(1):monthly?day.plusMonths(1):day.plusDays(1);
        }
        for(Map.Entry<LocalDate,Long> item:new TreeMap<>(daily).entrySet())
            result.merge(labels.format(item.getKey()),item.getValue(),Long::sum);
        return result;
    }
}
