package com.programmesport.adaptive;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Fixed synthetic documents and public map archives in the test APK's separate process: Android/JDK classes only.
 * App dependencies (including Kotlin) are deliberately absent from this process. */
public final class NativeDocumentProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "application/octet-stream"; }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        boolean regional = "it-courmayeur.pmtiles".equals(name) || "nz-aoraki.pmtiles".equals(name)
            || "fr-queyras.pmtiles".equals(name) || "it-courmayeur-vallees.pmtiles".equals(name)
            || "nz-aoraki-hooker.pmtiles".equals(name);
        if (getContext() == null) throw new FileNotFoundException("Synthetic provider unavailable");
        if (regional) {
            File file = new File(getContext().getCacheDir(), name);
            // The instrumentation prepares public fixtures through this descriptor. No app
            // class is loaded here and no arbitrary filename or user document is accepted.
            if ("w".equals(mode)) return ParcelFileDescriptor.open(file,
                ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
            if (!"r".equals(mode)) throw new FileNotFoundException("Synthetic mode refused");
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (!"r".equals(mode)) throw new FileNotFoundException("Synthetic document is read-only");
        try {
            if ("failed.tcx".equals(name)) {
                ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createReliablePipe();
                pipe[1].closeWithError("Synthetic provider disconnected");
                return pipe[0];
            }
            File file = new File(getContext().getCacheDir(), "native-synthetic-document.tcx");
            String text = "empty.tcx".equals(name) ? "" :
                "<TrainingCenterDatabase><Activities><Activity Sport=\"Running\"><Id>2026-01-02T10:00:00Z</Id><Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap></Activity></Activities></TrainingCenterDatabase>";
            try (FileOutputStream output = new FileOutputStream(file)) { output.write(text.getBytes(StandardCharsets.UTF_8)); }
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException failure) {
            FileNotFoundException error = new FileNotFoundException("Synthetic provider I/O interrupted");
            error.initCause(failure);
            throw error;
        }
    }
}
