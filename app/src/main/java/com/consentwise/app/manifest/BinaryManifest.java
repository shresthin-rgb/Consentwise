package com.consentwise.app.manifest;

import org.json.*;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/**
 * Read the compiled XML tree as data. No application code, resources or external entities are
 * loaded.
 */
public final class BinaryManifest {
    private static final int LIMIT = 8 * 1024 * 1024;
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private final ByteBuffer b;
    private String[] pool;
    private int budget = 2_000_000;

    private BinaryManifest(byte[] xml) {
        b = ByteBuffer.wrap(xml).order(ByteOrder.LITTLE_ENDIAN);
    }

    private int u(int i) {
        return Short.toUnsignedInt(b.getShort(i));
    }

    private static void check(boolean ok) throws IOException {
        if (!ok) throw new IOException("Invalid or oversized binary manifest");
    }

    private String str(int i) throws IOException {
        check(pool != null && i >= 0 && i < pool.length);
        budget -= pool[i].length() + 1;
        check(budget >= 0);
        return pool[i];
    }

    private void strings(int pos, int header, int end) throws IOException {
        check(header >= 28 && pool == null);
        int n = b.getInt(pos + 8), offset = b.getInt(pos + 20);
        boolean utf = (b.getInt(pos + 16) & 256) != 0;
        check(n >= 0 && n <= 100000 && offset >= header + n * 4 && offset <= end - pos);
        pool = new String[n];
        for (int i = 0; i < n; i++) {
            int off = b.getInt(pos + header + i * 4);
            check(off >= 0 && off < end - pos - offset);
            int at = pos + offset + off, len;
            if (utf) {
                if (b.get(at++) < 0) at++;
                len = b.get(at++) & 255;
                if (len >= 128) len = ((len & 127) << 8) | (b.get(at++) & 255);
            } else {
                len = u(at);
                at += 2;
                if (len >= 32768) {
                    len = ((len & 32767) << 16) | u(at);
                    at += 2;
                }
                check(len <= LIMIT / 2);
                len *= 2;
            }
            check(len >= 0 && len <= end - at);
            budget -= len;
            check(budget >= 0);
            pool[i] =
                    new String(
                            b.array(),
                            at,
                            len,
                            utf ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16LE);
        }
    }

    public static byte[] read(File apk) throws IOException {
        try (var z = new ZipFile(apk)) {
            var entry = z.getEntry("AndroidManifest.xml");
            check(entry != null && entry.getSize() > 0 && entry.getSize() <= LIMIT);
            try (var input = z.getInputStream(entry)) {
                byte[] data = input.readNBytes((int) entry.getSize());
                check(data.length == entry.getSize() && input.read() == -1);
                return data;
            }
        }
    }

    public static JSONObject parse(byte[] xml, String expected) throws Exception {
        check(xml.length >= 8 && xml.length <= LIMIT);
        return new BinaryManifest(xml).decode(expected);
    }

    private JSONObject decode(String pkg) throws Exception {
        check(u(0) == 3 && u(2) >= 8 && b.getInt(4) == b.capacity());
        ArrayDeque<String> stack = new ArrayDeque<>();
        Set<String> packages = new TreeSet<>(),
                providers = new TreeSet<>(),
                permissions = new TreeSet<>();
        JSONArray intents = new JSONArray();
        JSONObject intent = null;
        boolean root = false;
        for (int p = u(2); p < b.capacity(); ) {
            check(b.capacity() - p >= 8);
            int kind = u(p), head = u(p + 2), size = b.getInt(p + 4);
            check(head >= 8 && size >= head && size <= b.capacity() - p);
            int end = p + size, x = p + head;
            if (kind == 1) strings(p, head, end);
            if (kind == 0x102) {
                check(head >= 16 && end - x >= 20 && stack.size() < 128);
                String tag = str(b.getInt(x + 4)), parent = stack.peek();
                int start = u(x + 8), stride = u(x + 10), count = u(x + 12);
                check(start >= 20 && stride >= 20 && start + (long) stride * count <= end - x);
                Map<String, String> attrs = new HashMap<>();
                for (int i = 0; i < count; i++) {
                    int a = x + start + i * stride, ns = b.getInt(a), raw = b.getInt(a + 8);
                    String key = str(b.getInt(a + 4));
                    if (ns == -1 ? !"package".equals(key) : !ANDROID.equals(str(ns))) continue;
                    int type = b.get(a + 15) & 255;
                    if (raw >= 0 || type == 3)
                        attrs.put(key, str(raw >= 0 ? raw : b.getInt(a + 16)));
                }
                String name = attrs.get("name");
                if (stack.isEmpty()) {
                    check(!root && "manifest".equals(tag) && pkg.equals(attrs.get("package")));
                    root = true;
                }
                if (stack.size() == 1
                        && (tag.equals("uses-permission")
                                || tag.equals("uses-permission-sdk-23")
                                || tag.equals("uses-permission-sdk-m"))
                        && name != null) permissions.add(name);
                if (stack.size() == 2 && "queries".equals(parent)) {
                    if (tag.equals("package") && name != null) packages.add(name);
                    if (tag.equals("provider"))
                        for (String value : attrs.getOrDefault("authorities", "").split(";"))
                            if (!value.isEmpty()) providers.add(value);
                    if (tag.equals("intent")) {
                        intent =
                                new JSONObject()
                                        .put("actions", new JSONArray())
                                        .put("categories", new JSONArray())
                                        .put("data", new JSONArray());
                        intents.put(intent);
                    }
                }
                if (stack.size() == 3 && intent != null && "intent".equals(parent)) {
                    if (tag.equals("action") && name != null)
                        intent.getJSONArray("actions").put(name);
                    if (tag.equals("category") && name != null)
                        intent.getJSONArray("categories").put(name);
                    if (tag.equals("data")) intent.getJSONArray("data").put(new JSONObject(attrs));
                }
                stack.push(tag);
            } else if (kind == 0x103) {
                check(head >= 16 && end - x >= 8 && !stack.isEmpty());
                String tag = str(b.getInt(x + 4));
                check(stack.pop().equals(tag));
                if (tag.equals("intent") && stack.size() == 2) intent = null;
            }
            p = end;
        }
        check(root && stack.isEmpty());
        return new JSONObject()
                .put("package", pkg)
                .put("permissions", new JSONArray(permissions))
                .put("packages", new JSONArray(packages))
                .put("providers", new JSONArray(providers))
                .put("intents", intents);
    }

    public static final String[] FIELDS = {"permissions", "packages", "providers", "intents"};

    public static JSONObject extract(String pkg, long version, List<File> files) throws Exception {
        check(!files.isEmpty() && files.size() <= 256);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        JSONObject combined =
                new JSONObject().put("schema", 1).put("version", version).put("package", pkg);
        for (String key : FIELDS) combined.put(key, new JSONArray());
        int missing = 0, total = 0;
        for (int i = 0; i < files.size(); i++) {
            try {
                byte[] bytes = read(files.get(i));
                total += bytes.length;
                check(total <= 16 * 1024 * 1024);
                var piece = parse(bytes, pkg);
                sha.update(bytes);
                for (String key : FIELDS) {
                    var entries = piece.getJSONArray(key);
                    for (int j = 0; j < entries.length(); j++)
                        combined.getJSONArray(key).put(entries.get(j));
                }
            } catch (Exception ex) {
                if (i == 0) throw ex;
                missing++;
            }
        }
        for (String key : new String[] {"packages", "permissions", "providers"}) {
            Set<String> unique = new TreeSet<>();
            var entries = combined.getJSONArray(key);
            for (int j = 0; j < entries.length(); j++) unique.add(entries.getString(j));
            combined.put(key, new JSONArray(unique));
        }
        StringBuilder hash = new StringBuilder();
        for (byte v : sha.digest()) hash.append(String.format(Locale.ROOT, "%02x", v & 255));
        return combined.put("sha256", hash.toString())
                .put("missing", missing)
                .put("parts", files.size())
                .put(
                        "broad",
                        combined.getJSONArray("permissions")
                                .toString()
                                .contains("\"android.permission.QUERY_ALL_PACKAGES\""));
    }
}
