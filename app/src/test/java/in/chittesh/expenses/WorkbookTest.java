package in.chittesh.expenses;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.LocalDateTime;
import java.io.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

public class WorkbookTest {
    @Test public void xmlPartsContainTypedAmountsAndSafeText() throws Exception {
        Ledger ledger=new Ledger();
        LocalDateTime t=LocalDateTime.of(2026,12,10,5,30);
        ledger.categories.add("Food");
        ledger.set(0,0,t);
        ledger.set(1,10000,t);
        ledger.add(0,-5000,"Food",null,t);
        ledger.add(1,5000,"=A1 & <café>",null,t);
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        Workbook.write(buffer,ledger.entries);
        int count=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            ZipEntry part;
            while((part=zip.getNextEntry())!=null) {
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] chunk=new byte[1024];
                int size;
                while((size=zip.read(chunk))!=-1) bytes.write(chunk,0,size);
                org.w3c.dom.Document doc=DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new ByteArrayInputStream(bytes.toByteArray()));
                count++;
                if(part.getName().endsWith("styles.xml")) {
                    org.w3c.dom.Node formats=doc.getElementsByTagName("cellXfs").item(0);
                    assertEquals("2",formats.getLastChild().getAttributes().getNamedItem("numFmtId").getNodeValue());
                }
                if(part.getName().endsWith("sheet1.xml")) {
                    assertEquals("1",doc.getElementsByTagName("v").item(0).getParentNode().getAttributes().getNamedItem("s").getNodeValue());
                    assertEquals(3,doc.getElementsByTagName("row").getLength());
                    String sheet=doc.getDocumentElement().getTextContent();
                    assertTrue(sheet.contains("2026-12-10"));
                    assertTrue(sheet.contains("05:30:00"));
                    assertTrue(sheet.contains("Expense50.00UPIFood"));
                    assertTrue(sheet.contains("Money received50.00Cash"));
                    assertFalse(sheet.contains("100.00"));
                    assertEquals(21,doc.getElementsByTagName("c").getLength());
                    assertEquals(0,doc.getElementsByTagName("f").getLength());
                    assertEquals("50.00",doc.getElementsByTagName("v").item(0).getTextContent());
                    assertTrue(doc.getDocumentElement().getTextContent().contains("=A1 & <café>"));
                }
            }
        }
        assertEquals(6,count);
    }

    @Test public void paiseAndStyleRelationshipsArePreserved() throws Exception {
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        LocalDateTime t=LocalDateTime.of(2026,12,12,23,59,58);
        Workbook.write(output,java.util.Arrays.asList(
            new Ledger.Entry(1,-1,"Bus",t),new Ledger.Entry(0,12550,"A & B",t),
            new Ledger.Entry(1,-Ledger.MAX_PAISE,"Large",t)));
        java.util.Map<String,org.w3c.dom.Document> parts=new java.util.HashMap<>();
        try(ZipInputStream stream=new ZipInputStream(new ByteArrayInputStream(output.toByteArray()))) {
            ZipEntry entry;
            while((entry=stream.getNextEntry())!=null) {
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] chunk=new byte[2048];
                int n;
                while((n=stream.read(chunk))!=-1) bytes.write(chunk,0,n);
                parts.put(entry.getName(),DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new ByteArrayInputStream(bytes.toByteArray())));
            }
        }
        assertTrue(parts.containsKey("xl/styles.xml"));
        assertEquals("styles.xml",parts.get("xl/_rels/workbook.xml.rels")
            .getElementsByTagName("Relationship").item(1).getAttributes().getNamedItem("Target").getNodeValue());
        org.w3c.dom.Document sheet=parts.get("xl/worksheets/sheet1.xml");
        org.w3c.dom.NodeList cells=sheet.getElementsByTagName("v");
        assertEquals(3,cells.getLength());
        assertEquals("0.01",cells.item(0).getTextContent());
        assertEquals("125.50",cells.item(1).getTextContent());
        assertEquals("99999999999.99",cells.item(2).getTextContent());
        for(int i=0;i<3;i++) {
            org.w3c.dom.NamedNodeMap attrs=cells.item(i).getParentNode().getAttributes();
            assertEquals("1",attrs.getNamedItem("s").getNodeValue());
            assertNull(attrs.getNamedItem("t"));
        }
    }
}
