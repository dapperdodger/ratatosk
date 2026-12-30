package app.ratatosk.importing;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Serves small made-up guides, the way another app would. It runs in its own process, which has no Kotlin library,
 * so it has to be Java.
 */
public class TestFiles extends ContentProvider {
    public static Uri uri(String name) {
        return new Uri.Builder().scheme("content").authority("app.ratatosk.testfiles").appendPath(name).build();
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        File file = new File(getContext().getCacheDir(), name);
        if (name.equals("slow.txt")) android.os.SystemClock.sleep(6_000);
        try (FileOutputStream out = new FileOutputStream(file)) {
            if (name.equals("damaged.pdf")) {
                out.write("%PDF-1.4\nThe rest of this file is missing".getBytes());
            } else if (name.equals("locked.pdf")) {
                out.write(lockedPdf().getBytes());
            } else if (name.endsWith(".pdf")) {
                PdfDocument pdf = new PdfDocument();
                PdfDocument.Page page = pdf.startPage(new PdfDocument.PageInfo.Builder(300, 400, 1).create());
                page.getCanvas().drawText("Made-up PDF guide", 20, 40, new Paint());
                pdf.finishPage(page);
                pdf.writeTo(out);
                pdf.close();
            } else if (name.endsWith(".html")) {
                out.write("<!doctype html><h1>Made-up HTML guide</h1>".getBytes());
            } else if (!name.endsWith(".empty")) {
                out.write("Made-up text guide\n".getBytes());
            }
        } catch (IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    /** A PDF that needs a password. No password matches, which is all the test needs. */
    private static String lockedPdf() {
        String[] objects = {
            "<</Type/Catalog/Pages 2 0 R>>",
            "<</Type/Pages/Kids[3 0 R]/Count 1>>",
            "<</Type/Page/Parent 2 0 R/MediaBox[0 0 300 400]>>",
            "<</Filter/Standard/V 1/R 2/P -4/O<" + "ab".repeat(32) + ">/U<" + "cd".repeat(32) + ">>>",
        };
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        StringBuilder table = new StringBuilder("xref\n0 5\n0000000000 65535 f \n");
        for (int i = 0; i < objects.length; i++) {
            table.append(String.format(java.util.Locale.ROOT, "%010d 00000 n \n", pdf.length()));
            pdf.append(i + 1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");
        }
        String id = "<" + "ef".repeat(16) + ">";
        return pdf + table.toString() + "trailer\n<</Size 5/Root 1 0 R/Encrypt 4 0 R/ID[" + id + id + "]>>\nstartxref\n" + pdf.length() + "\n%%EOF";
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME});
        cursor.addRow(new Object[] {uri.getLastPathSegment()});
        return cursor;
    }

    private static final java.util.concurrent.atomic.AtomicInteger hits = new java.util.concurrent.atomic.AtomicInteger();

    /** "server" starts a web server and returns its port. "hits" returns how many connections it got. The first is its own. */
    @Override public android.os.Bundle call(String method, String arg, android.os.Bundle extras) {
        android.os.Bundle result = new android.os.Bundle();
        if (method.equals("hits")) {
            result.putInt("hits", hits.get());
            return result;
        }
        try {
            java.net.ServerSocket server = new java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"));
            hits.set(0);
            new Thread(() -> {
                while (true) {
                    try (java.net.Socket ignored = server.accept()) {
                        hits.incrementAndGet();
                    } catch (IOException e) {
                        return;
                    }
                }
            }).start();
            new java.net.Socket("127.0.0.1", server.getLocalPort()).close();
            result.putInt("port", server.getLocalPort());
            return result;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
