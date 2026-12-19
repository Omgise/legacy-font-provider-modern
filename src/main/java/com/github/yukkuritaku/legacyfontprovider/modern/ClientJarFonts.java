package com.github.yukkuritaku.legacyfontprovider.modern;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;

import org.apache.logging.log4j.Logger;

import com.github.yukkuritaku.legacyfontprovider.LegacyFontProviderMod;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import makamys.mclib.ext.assetdirector.AssetDownloadRedirector;

/**
 * Fetches the three 1.13 bitmap font sheets out of the Minecraft 26.3 client jar using HTTP Range
 * requests instead of downloading the whole 41 MB jar.
 *
 * <p>
 * The ZIP central directory of the 26.3 jar is ~3.5 MB; together with the 64 KB tail and the three
 * small PNG entries the transfer is ~3.6 MB.
 */
public final class ClientJarFonts {

    private static final Logger LOG = LegacyFontProviderMod.LOG;
    public static final String[] SHEETS = { "ascii", "accented", "nonlatin_european" };
    private static final int TAIL_BYTES = 65536;

    private ClientJarFonts() {}

    /** Returns the PNG bytes for {@link #SHEETS} in the same order. */
    public static byte[][] fetch() throws IOException {
        String url = AssetDownloadRedirector.redirect(resolveClientJarUrl());
        long start = System.currentTimeMillis();

        RangeResponse tail = getRange(url, -TAIL_BYTES, 0);
        long total = tail.total;
        int eocd = lastIndexOf(tail.data, new byte[] { 0x50, 0x4b, 0x05, 0x06 });
        if (eocd < 0) {
            throw new IOException("End of central directory not found in the jar tail");
        }
        long cdSize = u32(tail.data, eocd + 12);
        long cdOffset = u32(tail.data, eocd + 16);

        byte[] cd;
        long tailStart = total - tail.data.length;
        if (cdOffset >= tailStart) {
            int from = (int) (cdOffset - tailStart);
            cd = Arrays.copyOfRange(tail.data, from, (int) (from + cdSize));
        } else {
            cd = getRange(url, cdOffset, cdOffset + cdSize - 1).data;
        }

        Map<String, long[]> entries = new HashMap<>();
        int p = 0;
        while (p + 46 <= cd.length && u32(cd, p) == 0x02014b50L) {
            int method = u16(cd, p + 10);
            long csize = u32(cd, p + 20);
            long usize = u32(cd, p + 24);
            int nlen = u16(cd, p + 28);
            int elen = u16(cd, p + 30);
            int clen = u16(cd, p + 32);
            long localOffset = u32(cd, p + 42);
            String name = new String(cd, p + 46, nlen, StandardCharsets.UTF_8);
            for (String sheet : SHEETS) {
                if (name.equals("assets/minecraft/textures/font/" + sheet + ".png")) {
                    entries.put(sheet, new long[] { method, csize, usize, localOffset });
                }
            }
            p += 46 + nlen + elen + clen;
        }

        byte[][] result = new byte[SHEETS.length][];
        for (int i = 0; i < SHEETS.length; i++) {
            String sheet = SHEETS[i];
            long[] entry = entries.get(sheet);
            if (entry == null) {
                throw new IOException("Entry not found in the client jar: " + sheet);
            }
            byte[] header = getRange(url, entry[3], entry[3] + 29).data;
            int nlen = u16(header, 26);
            int elen = u16(header, 28);
            long dataStart = entry[3] + 30 + nlen + elen;
            byte[] data = getRange(url, dataStart, dataStart + entry[1] - 1).data;
            byte[] png;
            if (entry[0] == 0) {
                png = data;
            } else if (entry[0] == 8) {
                png = inflateRaw(data);
            } else {
                throw new IOException("Unsupported compression method " + entry[0] + " for " + sheet);
            }
            if (png.length != entry[2]) {
                LOG.warn("Unexpected size for {}: {} vs {}", sheet, png.length, entry[2]);
            }
            result[i] = png;
        }
        LOG.info("Fetched 3 font sheets from the 26.3 client jar in {} ms", System.currentTimeMillis() - start);
        return result;
    }

    /** The directory MCLib AssetDirector uses for its cache, or null when it cannot be found. */
    public static File findAssetDirectorDir() {
        String shared = System.getProperty("minecraft.sharedDataDir");
        if (shared == null || shared.isEmpty()) {
            shared = System.getenv("MINECRAFT_SHARED_DATA_DIR");
        }
        List<File> roots = new ArrayList<>();
        if (shared != null && !shared.isEmpty()) {
            roots.add(new File(shared));
        }
        File dir = Minecraft.getMinecraft().mcDataDir;
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParentFile()) {
            roots.add(dir);
        }
        for (File root : roots) {
            File ad = new File(root, "asset_director");
            if (ad.isDirectory()) {
                return ad;
            }
            ad = new File(root, "assets/asset_director");
            if (ad.isDirectory()) {
                return ad;
            }
        }
        return null;
    }

    private static String resolveClientJarUrl() throws IOException {
        File adDir = findAssetDirectorDir();
        if (adDir == null) {
            throw new IOException("AssetDirector cache directory not found");
        }
        File versionJson = new File(
            adDir,
            "versions/" + ModernFonts.MC_VERSION + "/" + ModernFonts.MC_VERSION + ".json");
        if (!versionJson.isFile()) {
            throw new IOException("Missing version json: " + versionJson);
        }
        try (InputStream in = new FileInputStream(versionJson)) {
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                .getAsJsonObject();
            return root.getAsJsonObject("downloads")
                .getAsJsonObject("client")
                .get("url")
                .getAsString();
        }
    }

    private static RangeResponse getRange(String url, long from, long to) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Range", "bytes=" + (from < 0 ? String.valueOf(from) : from + "-" + to));
        conn.setRequestProperty("User-Agent", "LegacyFontProvider");

        int code = conn.getResponseCode();
        if (code != 206 && code != 200) {
            throw new IOException("HTTP " + code + " for " + url);
        }
        long total = -1;
        String contentRange = conn.getHeaderField("Content-Range");
        if (contentRange != null) {
            int slash = contentRange.lastIndexOf('/');
            if (slash > 0) {
                total = Long.parseLong(contentRange.substring(slash + 1));
            }
        }
        byte[] data = readAll(conn.getInputStream());
        if (code == 200) {
            // The server ignored the Range header: emulate it from the full response.
            LOG.warn("Server did not honour Range for {}", url);
            total = data.length;
            if (from < 0) {
                data = data.length > TAIL_BYTES ? Arrays.copyOfRange(data, data.length - TAIL_BYTES, data.length)
                    : data;
            } else {
                int start = (int) Math.min(from, data.length);
                int end = (int) Math.min(to + 1, data.length);
                data = Arrays.copyOfRange(data, start, end);
            }
        }
        if (total < 0) {
            total = data.length;
        }
        return new RangeResponse(data, total);
    }

    private static byte[] inflateRaw(byte[] data) throws IOException {
        java.util.zip.Inflater inflater = new java.util.zip.Inflater(true);
        try {
            inflater.setInput(data);
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 4);
            byte[] buf = new byte[4096];
            while (!inflater.finished()) {
                int n;
                try {
                    n = inflater.inflate(buf);
                } catch (java.util.zip.DataFormatException e) {
                    throw new IOException("Invalid deflate data", e);
                }
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        break;
                    }
                } else {
                    out.write(buf, 0, n);
                }
            }
            return out.toByteArray();
        } finally {
            inflater.end();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = stream.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static int lastIndexOf(byte[] data, byte[] pattern) {
        outer: for (int i = data.length - pattern.length; i >= 0; i--) {
            for (int j = 0; j < pattern.length; j++) {
                if (data[i + j] != pattern[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private static int u16(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static long u32(byte[] data, int offset) {
        return (u16(data, offset) | ((long) u16(data, offset + 2) << 16));
    }

    private static final class RangeResponse {

        final byte[] data;
        final long total;

        RangeResponse(byte[] data, long total) {
            this.data = data;
            this.total = total;
        }
    }
}
