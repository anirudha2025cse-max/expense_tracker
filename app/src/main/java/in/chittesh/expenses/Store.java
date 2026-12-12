package in.chittesh.expenses;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;

final class Store {
    private final Path file;

    Store(Path directory) { file=directory.resolve("ledger.v1"); }

    Ledger read() throws IOException {
        Ledger data=new Ledger();
        if(Files.notExists(file)) return data;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if(in.readInt()!=1) throw new IOException("Unknown ledger version");
            data.theme=in.readInt();
            data.reminded=in.readUTF();
            for(int i=0;i<2;i++) {
                if(in.readBoolean()) data.set(i,in.readLong(),LocalDateTime.parse(in.readUTF()));
            }
            data.categories.clear();
            int categories=in.readInt();
            for(int i=0;i<categories;i++) data.categories.add(in.readUTF());
            int count=in.readInt();
            for(int i=0;i<count;i++) {
                data.entries.add(new Ledger.Entry(in.readInt(),in.readLong(),in.readUTF(),
                    LocalDateTime.parse(in.readUTF())));
            }
            if(count<0 || categories<0 || in.read()!=-1) throw new IOException("Invalid ledger");
        } catch(java.time.DateTimeException error) {
            throw new IOException("Invalid ledger timestamp",error);
        }
        validate(data);
        return data;
    }

    private static void validate(Ledger data) throws IOException {
        try { data.validate(); }
        catch(IllegalArgumentException | ArithmeticException error) {
            throw new IOException("Ledger failed validation",error);
        }
    }

    void save(Ledger data) throws IOException {
        validate(data);
        Path pending=file.resolveSibling("ledger.pending");
        try(FileOutputStream stream=new FileOutputStream(pending.toFile());
            DataOutputStream out=new DataOutputStream(new BufferedOutputStream(stream))) {
            out.writeInt(1);
            out.writeInt(data.theme);
            out.writeUTF(data.reminded);
            for(int i=0;i<2;i++) {
                out.writeBoolean(data.cutoff[i]!=null);
                if(data.cutoff[i]!=null) {
                    out.writeLong(data.baseline[i]);
                    out.writeUTF(data.cutoff[i].toString());
                }
            }
            out.writeInt(data.categories.size());
            for(String category:data.categories) out.writeUTF(category);
            out.writeInt(data.entries.size());
            for(Ledger.Entry entry:data.entries) {
                out.writeInt(entry.method);
                out.writeLong(entry.amount);
                out.writeUTF(entry.label);
                out.writeUTF(entry.time.toString());
            }
            out.flush();
            stream.getFD().sync();
        }
        Files.move(pending,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
}
