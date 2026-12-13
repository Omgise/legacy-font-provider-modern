package com.github.yukkuritaku.legacyfontprovider.modern;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

/**
 * Resolves {@code legacyfontprovider:} font resources from the generated modern-font cache first,
 * falling back to the regular resource manager (bundled jar / resource packs).
 */
public final class ModernFonts {

    /** Minecraft version whose assets we pull through MCLib's AssetDirector. */
    public static final String MC_VERSION = "26.3";
    public static final String DOMAIN = "legacyfontprovider";

    private static File dir;

    private ModernFonts() {}

    public static synchronized File dir() {
        if (dir == null) {
            dir = new File(new File(Minecraft.getMinecraft().mcDataDir, "config"), "legacyfontprovider/modern");
        }
        return dir;
    }

    public static File local(ResourceLocation location) {
        if (!DOMAIN.equals(location.getResourceDomain())) {
            return null;
        }
        return new File(dir(), "assets/" + DOMAIN + "/" + location.getResourcePath());
    }

    public static InputStream open(IResourceManager manager, ResourceLocation location) throws IOException {
        File file = local(location);
        if (file != null && !file.isFile()) {
            // First font load before the cache exists (or the pre-generation hook did not run yet)
            UnifontImport.ensure(manager);
            file = local(location);
        }
        if (file != null && file.isFile()) {
            return new BufferedInputStream(new FileInputStream(file));
        }
        return manager.getResource(location)
            .getInputStream();
    }

    public static boolean isGenerated() {
        return local(new ResourceLocation(DOMAIN, "font/glyph_sizes.bin")).isFile();
    }
}
