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
        try (FileOutputStream out = new FileOutputStream(file)) {
            if (name.endsWith(".pdf")) {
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

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME});
        cursor.addRow(new Object[] {uri.getLastPathSegment()});
        return cursor;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
