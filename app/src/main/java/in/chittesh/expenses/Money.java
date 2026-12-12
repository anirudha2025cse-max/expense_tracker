package in.chittesh.expenses;

import java.math.BigDecimal;

final class Money {
    private Money() {}

    static String decimal(long paise) {
        return BigDecimal.valueOf(paise,2).toPlainString();
    }

    static String format(long paise) {
        String value=decimal(paise);
        int point=value.indexOf('.');
        StringBuilder digits=new StringBuilder(value.substring(paise<0?1:0,point));
        for(int i=digits.length()-3;i>0;i-=2) digits.insert(i,',');
        return (paise<0?"−₹":"₹")+digits+value.substring(point);
    }
}
