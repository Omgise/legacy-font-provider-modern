package com.github.yukkuritaku.legacyfontprovider;

import net.minecraft.client.Minecraft;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.github.yukkuritaku.legacyfontprovider.modern.ModernFonts;
import com.github.yukkuritaku.legacyfontprovider.modern.UnifontImport;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLConstructionEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import makamys.mclib.core.MCLib;
import makamys.mclib.ext.assetdirector.ADConfig;
import makamys.mclib.ext.assetdirector.AssetDirectorAPI;

@Mod(
    modid = LegacyFontProviderMod.MOD_ID,
    version = Tags.VERSION,
    name = "LegacyFontProvider",
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required:unicodefix@[1.3,);")
public class LegacyFontProviderMod {

    public static final String MOD_ID = "legacyfontprovider";
    public static final Logger LOG = LogManager.getLogger(MOD_ID);

    /**
     * Ask MCLib's AssetDirector for the modern assets. Runs before pre-init, so the files are
     * downloaded (and exposed as the {@code minecraft_26.3} resource domain) before the font is loaded.
     */
    @Mod.EventHandler
    public void onConstruction(FMLConstructionEvent event) {
        try {
            MCLib.init();
            if (UnifontImport.isCacheValid()) {
                // Nothing to download: drop the 41 MB client jar left over from the last generation
                UnifontImport.deleteClientJar();
                LOG.debug(
                    "Modern font cache is present; skipping the Minecraft {} asset download",
                    ModernFonts.MC_VERSION);
                return;
            }
            ADConfig config = new ADConfig();
            config.addJar(ModernFonts.MC_VERSION);
            config.addObject(ModernFonts.MC_VERSION, "minecraft/font/unifont.zip");
            AssetDirectorAPI.register(config);
        } catch (Throwable t) {
            LOG.error("Could not register modern font asset download", t);
        }
    }

    /** Generate the pages/glyph_sizes once the downloaded assets are available. */
    @Mod.EventHandler
    public void onLoadComplete(FMLLoadCompleteEvent event) {
        if (FMLCommonHandler.instance()
            .getSide()
            .isClient()) {
            UnifontImport.ensure(
                Minecraft.getMinecraft()
                    .getResourceManager());
        }
    }
}
