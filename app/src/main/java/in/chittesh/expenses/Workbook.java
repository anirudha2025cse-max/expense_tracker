package in.chittesh.expenses;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

final class Workbook {
    private static final String REL="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String SHEET="http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    static void write(OutputStream target,List<Ledger.Entry> entries) throws IOException {
        try(ZipOutputStream zip=new ZipOutputStream(target)) {
            part(zip,"[Content_Types].xml","<Types xmlns='http://schemas.openxmlformats.org/package/2006/content-types'>"+
                "<Default Extension='rels' ContentType='application/vnd.openxmlformats-package.relationships+xml'/>"+
                "<Override PartName='/xl/styles.xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml'/>"+
                "<Override PartName='/xl/workbook.xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml'/>"+
                "<Override PartName='/xl/worksheets/sheet1.xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml'/></Types>");
            part(zip,"_rels/.rels",relationship("officeDocument","xl/workbook.xml"));
            part(zip,"xl/_rels/workbook.xml.rels",relationship("worksheet","worksheets/sheet1.xml"));
            // Built-in number format 2 is 0.00. Keep the underlying Excel cells numeric.
            part(zip,"xl/styles.xml","<styleSheet xmlns='"+SHEET+"'>"+
                "<fonts count='1'><font><sz val='11'/><name val='Calibri'/></font></fonts>"+
                "<fills count='2'><fill><patternFill patternType='none'/></fill><fill><patternFill patternType='gray125'/></fill></fills>"+
                "<borders count='1'><border/></borders><cellStyleXfs count='1'><xf numFmtId='0' fontId='0' fillId='0' borderId='0'/></cellStyleXfs>"+
                "<cellXfs count='2'><xf xfId='0' numFmtId='0' fontId='0' fillId='0' borderId='0'/>"+
                "<xf xfId='0' numFmtId='2' applyNumberFormat='1' fontId='0' fillId='0' borderId='0'/></cellXfs>"+
                "<cellStyles count='1'><cellStyle name='Normal' xfId='0' builtinId='0'/></cellStyles></styleSheet>");
            part(zip,"xl/workbook.xml","<workbook xmlns='"+SHEET+"' xmlns:r='"+REL+"'><sheets>"+
                "<sheet name='Transactions' sheetId='1' r:id='rId1'/></sheets></workbook>");
            zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            Writer out=new OutputStreamWriter(zip,StandardCharsets.UTF_8);
            out.write("<worksheet xmlns='"+SHEET+"'><cols><col min='1' max='7' width='22' customWidth='1'/></cols><sheetData>");
            row(out,false,"Date","Time","Transaction type","Amount in INR","Payment method","Category","Description");
            for(Ledger.Entry e:entries) {
                boolean expense=e.amount<0;
                row(out,true,e.time.toLocalDate().toString(),e.time.format(DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT)),
                    expense?"Expense":"Money received",Money.decimal(Math.abs(e.amount)),
                    Ledger.METHODS[e.method],expense?e.label:"",expense?"":e.label);
            }
            out.write("</sheetData></worksheet>");
            out.flush();
            zip.closeEntry();
        }
    }

    private static String relationship(String type,String target) {
        return "<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'>"+
            "<Relationship Id='rId1' Type='"+REL+"/"+type+"' Target='"+target+"'/>"+
            (type.equals("worksheet")?"<Relationship Id='rId2' Type='"+REL+"/styles' Target='styles.xml'/>":"")+
            "</Relationships>";
    }

    private static void part(ZipOutputStream zip,String name,String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void row(Writer out,boolean numeric,String... cells) throws IOException {
        out.write("<row>");
        for(int i=0;i<cells.length;i++) {
            if(numeric && i==3) out.write("<c s='1'><v>"+cells[i]+"</v></c>");
            else {
                String text=cells[i].replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]","")
                    .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
                out.write("<c t='inlineStr'><is><t>"+text+"</t></is></c>");
            }
        }
        out.write("</row>");
    }
}
