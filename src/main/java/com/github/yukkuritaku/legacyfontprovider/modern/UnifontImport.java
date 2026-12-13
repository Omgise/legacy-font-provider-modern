package com.github.yukkuritaku.legacyfontprovider.modern;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;

import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.Logger;

import com.github.yukkuritaku.legacyfontprovider.LegacyFontProviderMod;

/**
 * Generates the modern font assets at runtime so the mod jar does not have to ship any
 * Minecraft pixels:
 *
 * <ul>
 * <li>1.13 style bitmap sheets come from the 26.3 client jar (via MCLib AssetDirector);</li>
 * <li>256 unicode pages + glyph_sizes are rebuilt from the 26.3 {@code unifont.zip};</li>
 * <li>1.7.10's own glyph_sizes/pages are used to keep unchanged glyph widths and backfill
 * glyphs that Unifont no longer carries.</li>
 * </ul>
 */
public final class UnifontImport {

    private static final Logger LOG = LegacyFontProviderMod.LOG;
    private static final String[] SHEETS = { "ascii", "accented", "nonlatin_european" };
    /** Bump when the generated output changes so existing caches are rebuilt. */
    private static final int GENERATOR_VERSION = 2;
    private static boolean attempted;

    private UnifontImport() {}

    public static synchronized void ensure(IResourceManager manager) {
        if (attempted) {
            return;
        }
        attempted = true;
        if (isCacheValid()) {
            LOG.debug("Modern font cache is up to date");
            return;
        }
        long start = System.currentTimeMillis();
        try {
            File root = ModernFonts.dir();
            File sizesFile = new File(root, "assets/legacyfontprovider/font/glyph_sizes.bin");
            File stampFile = new File(root, "stamp.txt");

            byte[] unifontZip = readAll(
                manager,
                new ResourceLocation("minecraft_" + ModernFonts.MC_VERSION, "font/unifont.zip"));
            String stamp = GENERATOR_VERSION + ":" + sha1(unifontZip);
            if (sizesFile.isFile() && stampFile.isFile() && stamp.equals(readString(stampFile))) {
                LOG.debug("Modern font cache is up to date ({})", stamp);
                return;
            }

            LOG.info("Generating modern font assets from MC {} unifont (this happens once)", ModernFonts.MC_VERSION);

            File texDir = new File(root, "assets/legacyfontprovider/textures/font");
            mkdirs(texDir);
            for (String sheet : SHEETS) {
                byte[] png = readAll(
                    manager,
                    new ResourceLocation("minecraft_" + ModernFonts.MC_VERSION, "textures/font/" + sheet + ".png"));
                write(new File(texDir, sheet + ".png"), normalizeSheet(png));
            }

            String[] hex = new String[65536];
            readHex(unifontZip, hex);

            byte[] vanillaSizes = readAll(manager, new ResourceLocation("minecraft", "font/glyph_sizes.bin"));
            byte[] sizes = new byte[65536];
            boolean[] assigned = loadBits("/legacyfontprovider/assigned-bmp.bin");
            boolean[] wide = loadBits("/legacyfontprovider/wide-bmp.bin");

            for (int page = 0; page < 256; page++) {
                BufferedImage out = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
                int[] outPix = ((DataBufferInt) out.getRaster()
                    .getDataBuffer()).getData();
                int[] vanPix = loadVanillaPage(manager, page);

                for (int a = 0; a < 256; a++) {
                    int cp = (page << 8) | a;
                    String glyph = hex[cp];
                    boolean draw = glyph != null && assigned[cp];
                    int left = -1, right = -1, width = 0;
                    if (draw) {
                        width = glyph.length() / 4;
                        int col = cp % 16, row = (cp >> 4) & 15;
                        for (int y = 0; y < 16; y++) {
                            int bits = Integer.parseInt(glyph.substring(y * (width / 4), (y + 1) * (width / 4)), 16);
                            for (int x = 0; x < width; x++) {
                                if (((bits >> (width - 1 - x)) & 1) != 0) {
                                    outPix[(row * 16 + y) * 256 + col * 16 + x] = 0xFFFFFFFF;
                                    if (left < 0 || x < left) {
                                        left = x;
                                    }
                                    if (x + 1 > right) {
                                        right = x + 1;
                                    }
                                }
                            }
                        }
                    }

                    if (left >= 0) {
                        boolean same = vanPix != null && sameCell(vanPix, cp, width, glyph);
                        if (same && vanillaSizes[cp] != 0) {
                            sizes[cp] = vanillaSizes[cp];
                        } else if (width == 16 && wide[cp]) {
                            sizes[cp] = 0x0F;
                        } else {
                            sizes[cp] = (byte) ((left << 4) | (right - 1));
                        }
                    } else if (vanillaSizes[cp] != 0) {
                        // 1.7.10 had this glyph (spaces, a few marks) - keep its width and pixels
                        sizes[cp] = vanillaSizes[cp];
                        copyCell(vanPix, outPix, cp);
                    }
                }

                File outFile = new File(texDir, String.format("unicode_page_%02x.png", page));
                ImageIO.write(out, "png", outFile);
            }

            File fontDir = new File(root, "assets/legacyfontprovider/font");
            mkdirs(fontDir);
            write(new File(fontDir, "glyph_sizes.bin"), sizes);
            writeString(stampFile, stamp);
            LOG.info("Modern font assets generated in {} ms", System.currentTimeMillis() - start);
            deleteClientJar();
        } catch (Throwable t) {
            LOG.error("Could not generate modern font assets; unicode glyphs may be missing", t);
        }
    }

    /** True if a complete cache for this generator version is on disk. */
    public static boolean isCacheValid() {
        try {
            File root = ModernFonts.dir();
            File stampFile = new File(root, "stamp.txt");
            if (!stampFile.isFile() || !readString(stampFile).startsWith(GENERATOR_VERSION + ":")) {
                return false;
            }
            if (!new File(root, "assets/legacyfontprovider/font/glyph_sizes.bin").isFile()) {
                return false;
            }
            File texDir = new File(root, "assets/legacyfontprovider/textures/font");
            for (String sheet : SHEETS) {
                if (!new File(texDir, sheet + ".png").isFile()) {
                    return false;
                }
            }
            for (int page = 0; page < 256; page++) {
                if (!new File(texDir, String.format("unicode_page_%02x.png", page)).isFile()) {
                    return false;
                }
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Removes the 41 MB Minecraft 26.3 client jar from MCLib's cache; only needed while generating. */
    public static void deleteClientJar() {
        try {
            File jar = findClientJar();
            if (jar == null) {
                return;
            }
            long size = jar.length();
            if (jar.delete()) {
                LOG.info(
                    "Deleted MC {} client jar ({}) to free {} MB",
                    ModernFonts.MC_VERSION,
                    jar,
                    size / (1024 * 1024));
            } else {
                LOG.debug("Could not delete {} (still in use); it will be removed on the next launch", jar);
            }
        } catch (Throwable t) {
            LOG.debug("Could not remove the MC {} client jar", ModernFonts.MC_VERSION, t);
        }
    }

    /**
     * MCLib's AssetDirector directory is {@code <assets dir>/asset_director} (or next to it for the
     * old launcher). The assets dir is launcher-specific, so look at the game dir and its ancestors.
     */
    private static File findClientJar() {
        String shared = System.getProperty("minecraft.sharedDataDir");
        if (shared == null || shared.isEmpty()) {
            shared = System.getenv("MINECRAFT_SHARED_DATA_DIR");
        }
        java.util.List<File> roots = new java.util.ArrayList<>();
        if (shared != null && !shared.isEmpty()) {
            roots.add(new File(shared));
        }
        File dir = net.minecraft.client.Minecraft.getMinecraft().mcDataDir;
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParentFile()) {
            roots.add(dir);
        }
        String path = "asset_director/versions/" + ModernFonts.MC_VERSION + "/" + ModernFonts.MC_VERSION + ".jar";
        for (File root : roots) {
            File jar = new File(root, path);
            if (jar.isFile()) {
                return jar;
            }
            jar = new File(root, "assets/" + path);
            if (jar.isFile()) {
                return jar;
            }
        }
        return null;
    }

    private static boolean sameCell(int[] vanPix, int cp, int width, String glyph) {
        int col = cp % 16, row = (cp >> 4) & 15;
        for (int y = 0; y < 16; y++) {
            int bits = Integer.parseInt(glyph.substring(y * (width / 4), (y + 1) * (width / 4)), 16);
            for (int x = 0; x < 16; x++) {
                boolean vanInk = (vanPix[(row * 16 + y) * 256 + col * 16 + x] >>> 24) != 0;
                boolean uniInk = x < width && ((bits >> (width - 1 - x)) & 1) != 0;
                if (vanInk != uniInk) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void copyCell(int[] vanPix, int[] outPix, int cp) {
        if (vanPix == null) {
            return;
        }
        int col = cp % 16, row = (cp >> 4) & 15;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = (row * 16 + y) * 256 + col * 16 + x;
                if ((vanPix[idx] >>> 24) != 0) {
                    outPix[idx] = 0xFFFFFFFF;
                }
            }
        }
    }

    private static int[] loadVanillaPage(IResourceManager manager, int page) {
        try (InputStream in = manager
            .getResource(new ResourceLocation("minecraft", String.format("textures/font/unicode_page_%02x.png", page)))
            .getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                return null;
            }
            BufferedImage argb = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            argb.getGraphics()
                .drawImage(image, 0, 0, null);
            return ((DataBufferInt) argb.getRaster()
                .getDataBuffer()).getData();
        } catch (IOException e) {
            return null;
        }
    }

    private static void readHex(byte[] zip, String[] out) throws IOException {
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = zin.getNextEntry()) != null) {
                if (!entry.getName()
                    .endsWith(".hex")) {
                    continue;
                }
                BufferedReader reader = new BufferedReader(new InputStreamReader(zin, StandardCharsets.US_ASCII));
                String line;
                while ((line = reader.readLine()) != null) {
                    int colon = line.indexOf(':');
                    if (colon <= 0) {
                        continue;
                    }
                    int cp = Integer.parseInt(line.substring(0, colon), 16);
                    if (cp >= 0 && cp < 0x10000) {
                        out[cp] = line.substring(colon + 1)
                            .trim();
                    }
                }
                return;
            }
        }
    }

    private static boolean[] loadBits(String resource) throws IOException {
        boolean[] bits = new boolean[65536];
        try (InputStream in = UnifontImport.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Missing classpath resource " + resource);
            }
            for (int i = 0; i < 8192; i++) {
                int b = in.read();
                if (b < 0) {
                    break;
                }
                for (int j = 0; j < 8; j++) {
                    bits[i * 8 + j] = (b & (1 << j)) != 0;
                }
            }
        }
        return bits;
    }

    /**
     * LFP's width scan treats every pixel with luminance 1 as ink, and Mojang's 1.13 sheets store
     * fully transparent pixels as white. Left untouched, every glyph would measure as the full cell
     * width (monospace-looking text). Make transparent pixels black while preserving alpha.
     */
    private static byte[] normalizeSheet(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) {
            return png;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = new int[width * height];
        image.getRGB(0, 0, width, height, pixels, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            if ((pixels[i] >>> 24) == 0) {
                pixels[i] = 0;
            }
        }
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, width, height, pixels, 0, width);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(out, "png", bytes);
        return bytes.toByteArray();
    }

    private static byte[] readAll(IResourceManager manager, ResourceLocation location) throws IOException {
        try (InputStream in = ModernFonts.open(manager, location)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static String readString(File file) throws IOException {
        try (InputStream in = new BufferedInputStream(new java.io.FileInputStream(file))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[256];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.US_ASCII).trim();
        }
    }

    private static void writeString(File file, String value) throws IOException {
        write(file, value.getBytes(StandardCharsets.US_ASCII));
    }

    private static void write(File file, byte[] data) throws IOException {
        mkdirs(file.getParentFile());
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(data);
        }
    }

    private static void mkdirs(File dir) {
        if (dir != null && !dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IllegalStateException("Could not create " + dir);
        }
    }

    private static String sha1(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                .digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(data.length);
        }
    }
}
