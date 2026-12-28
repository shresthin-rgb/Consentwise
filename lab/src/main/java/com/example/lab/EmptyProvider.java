package com.example.lab;

import android.content.*;
import android.net.Uri;

public class EmptyProvider extends ContentProvider {
    public boolean onCreate() {
        return true;
    }

    public android.database.Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        return null;
    }

    public String getType(Uri uri) {
        return null;
    }

    public Uri insert(Uri uri, ContentValues v) {
        return null;
    }

    public int delete(Uri uri, String s, String[] a) {
        return 0;
    }

    public int update(Uri uri, ContentValues v, String s, String[] a) {
        return 0;
    }
}
