package com.programmesport.adaptive;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import com.programmesport.adaptive.test.BuildConfig;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Fixed synthetic documents and public map archives in the test APK's separate process: Android/JDK classes only.
 * App dependencies (including Kotlin) are deliberately absent from this process. */
public final class NativeDocumentProvider extends ContentProvider {
    public static final String D20_AUTHORITY = "com.programmesport.adaptive.d20.test.native-test-documents";
    private static final String D20_APP = "com.programmesport.adaptive.d20";
    private String registeredAuthority;

    @Override public void attachInfo(Context context, ProviderInfo info) {
        registeredAuthority = info.authority;
        super.attachInfo(context, info);
    }

    /** The test APK has its own UID/process. Do not trust URI arguments as actor identity. */
    private void requireIsolatedCaller(Uri uri) throws FileNotFoundException {
        if (!BuildConfig.D20_ISOLATED_FIXTURE) {
            if (D20_AUTHORITY.equals(uri.getAuthority())) throw new FileNotFoundException("D20 provider unavailable");
            return;
        }
        Context context = getContext();
        if (context == null || !context.getPackageName().equals(D20_APP + ".test") ||
            !D20_AUTHORITY.equals(registeredAuthority) || !D20_AUTHORITY.equals(uri.getAuthority()) ||
            !"content".equals(uri.getScheme()) || uri.getPathSegments().size() != 1 ||
            uri.getQuery() != null || uri.getFragment() != null)
            throw new FileNotFoundException("D20 document identity refused");
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo app = pm.getApplicationInfo(D20_APP, PackageManager.GET_META_DATA);
            String source = BuildConfig.D20_SOURCE_REVISION;
            if (!source.matches("[0-9a-f]{40}") || source.equals("0000000000000000000000000000000000000000") ||
                app.metaData == null || !source.equals(app.metaData.getString("com.programmesport.d20.source")) ||
                !"isolated-v1".equals(app.metaData.getString("com.programmesport.d20.kind")) ||
                !app.enabled || app.uid < 10000 || app.uid == context.getApplicationInfo().uid ||
                Binder.getCallingUid() != app.uid ||
                pm.checkSignatures(D20_APP, context.getPackageName()) != PackageManager.SIGNATURE_MATCH)
                throw new FileNotFoundException("D20 document caller refused");
        } catch (PackageManager.NameNotFoundException missing) {
            throw new FileNotFoundException("D20 target missing");
        }
        String name = uri.getLastPathSegment();
        if (!"valid.disguised".equals(name) && !"empty.tcx".equals(name) && !"failed.tcx".equals(name) &&
            !isRegional(name)) throw new FileNotFoundException("D20 synthetic document refused");
    }

    private static boolean isRegional(String name) {
        return "it-courmayeur.pmtiles".equals(name) || "nz-aoraki.pmtiles".equals(name)
            || "fr-queyras.pmtiles".equals(name) || "it-courmayeur-vallees.pmtiles".equals(name)
            || "nz-aoraki-hooker.pmtiles".equals(name);
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "application/octet-stream"; }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        requireIsolatedCaller(uri);
        String name = uri.getLastPathSegment();
        boolean regional = isRegional(name);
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
