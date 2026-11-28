package net.ena.util;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModrinthMinecraftVersionTest {
    @Test
    void usesRawMinecraftIdInsteadOfTheLoaderAlias() {
        SharedConstants.tryDetectVersion();
        assertEquals(System.getProperty("ena.test.minecraftVersion"), ModrinthUpdateChecker.currentMinecraftVersion());
    }
}
