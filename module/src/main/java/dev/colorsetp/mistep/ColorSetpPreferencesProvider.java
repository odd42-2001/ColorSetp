package dev.colorsetp.mistep;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/** Read-only provider protected by WRITE_SECURE_SETTINGS, consumed by SystemUI. */
public final class ColorSetpPreferencesProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        if(!"/startup".equals(uri.getPath()))throw new IllegalArgumentException("Unknown preference");
        MatrixCursor result=new MatrixCursor(new String[]{"auto_start"});
        result.addRow(new Object[]{getContext().getSharedPreferences("preferences",0).getBoolean("auto_start",false)?1:0});return result;
    }
    @Override public String getType(Uri uri){return "vnd.android.cursor.item/vnd.colorsetp.preferences";}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException("Read only");}
    @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException("Read only");}
    @Override public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException("Read only");}
}
