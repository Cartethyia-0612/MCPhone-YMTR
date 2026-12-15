package dev.ymtrphone.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The app icon is also the mod icon, so both loader metadata files must resolve to the shipped PNG. */
class BrandingAssetsTest {
    private static final String ICON_PATH = "assets/ymtrphone/textures/app/transit.png";

    @Test
    void runtimeIconIsSharedByTheAppAndBothLoaders() throws Exception {
        ClassLoader loader = BrandingAssetsTest.class.getClassLoader();
        BufferedImage image;
        try (InputStream in = loader.getResourceAsStream(ICON_PATH)) {
            assertNotNull(in, "runtime icon is missing from the resources");
            image = ImageIO.read(in);
        }
        assertNotNull(image, "runtime icon is not a readable image");
        assertEquals(1024, image.getWidth(), "runtime icon width");
        assertEquals(1024, image.getHeight(), "runtime icon height");
        assertTrue(image.getColorModel().hasAlpha(), "runtime icon keeps its transparent background");
        assertEquals(0, image.getRGB(0, 0) >>> 24, "top-left corner is transparent");

        int matched = ownMetadata(loader, "fabric.mod.json", "\"id\": \"ymtrphone\"",
                "\"icon\": \"" + ICON_PATH + "\"")
                + ownMetadata(loader, "META-INF/mods.toml", "modId = \"ymtrphone\"",
                "logoFile = \"" + ICON_PATH + "\"");
        assertEquals(1, matched, "exactly this loader's mod metadata must point at the shared runtime icon");
    }

    /*
     * Dependency jars on the test classpath may contain unrelated metadata with these same names.
     * Match ours by mod id, and inspect every candidate so classpath order cannot hide it.
     */
    private static int ownMetadata(ClassLoader loader, String path, String modId, String icon)
            throws Exception {
        int matched = 0;
        Enumeration<URL> resources = loader.getResources(path);
        while (resources.hasMoreElements()) {
            try (InputStream in = resources.nextElement().openStream()) {
                String metadata = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                if (!metadata.contains(modId)) continue;
                matched++;
                assertTrue(metadata.contains(icon), path + " must point at the shared runtime icon");
            }
        }
        return matched;
    }
}
