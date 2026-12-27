package cn.tealc.asmr.player;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VlcNativeLoaderTest {

    @Test
    void mapsMacRuntimeArchitectureToBundledLibraries() {
        assertEquals("macos-aarch64", VlcNativeLoader.platformDirName("Mac OS X", "aarch64"));
        assertEquals("macos-aarch64", VlcNativeLoader.platformDirName("macOS", "arm64"));
        assertEquals("macos-x86_64", VlcNativeLoader.platformDirName("Mac OS X", "x86_64"));
        assertEquals("macos-x86_64", VlcNativeLoader.platformDirName("Mac OS X", "amd64"));
    }

    @Test
    void locatesAppResourcesBesideTheMacLauncherDirectory() {
        Path contents = Path.of("播放器 Test.app", "Contents");
        File launcherDir = contents.resolve("MacOS").toFile();
        assertEquals(contents.resolve("app/vlc").toFile(),
                VlcNativeLoader.vlcRootCandidates(null, launcherDir).getFirst());
    }
}
