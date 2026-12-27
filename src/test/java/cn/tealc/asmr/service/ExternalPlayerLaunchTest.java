package cn.tealc.asmr.service;

import cn.tealc.asmr.config.Config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端到端验证：用一个记录参数的临时脚本充当播放器，确认确实被拉起且收到正确地址。
 */
class ExternalPlayerLaunchTest {

    @TempDir
    Path tempDir;

    @Test
    void launchesConfiguredExecutableWithResolvedUrl() throws Exception {
        String url = "https://example.test/movie.mp4";
        assertEquals(List.of(url), launchAndReadArguments("", url));
    }

    @Test
    void customTemplateIsPassedThrough() throws Exception {
        String media = "video files/clip.mkv";
        assertEquals(List.of("--fullscreen", media), launchAndReadArguments("--fullscreen {url}", media));
    }

    private List<String> launchAndReadArguments(String template, String url) throws Exception {
        boolean windows = java.io.File.separatorChar == '\\';
        Path script = tempDir.resolve(windows ? "player.cmd" : "test player.sh");
        Path output = tempDir.resolve(script.getFileName() + ".args");
        // 每个参数占一行，写完后才改名，避免测试读到半截输出。
        if (windows) {
            Files.writeString(script, """
                    @echo off
                    (for %%a in (%*) do echo %%~a)> "%~f0.tmp"
                    move /y "%~f0.tmp" "%~f0.args"
                    """.replace("\n", "\r\n"));
        } else {
            Files.writeString(script, """
                    #!/bin/sh
                    printf '%s\\n' "$@" > "$0.tmp" && mv "$0.tmp" "$0.args"
                    """);
            assertTrue(script.toFile().setExecutable(true));
        }

        String previousPath = Config.setting.externalPlayerPath.get();
        String previousArgs = Config.setting.externalPlayerArgs.get();
        try {
            Config.setting.externalPlayerPath.set(script.toString());
            Config.setting.externalPlayerArgs.set(template);
            ExternalPlayerService.LaunchResult result = new ExternalPlayerService().launch(url);
            assertTrue(result.success(), result.message());

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!Files.exists(output) && System.nanoTime() < deadline) {
                Thread.sleep(50);
            }
            assertTrue(Files.exists(output), "播放器应收到启动参数");
            return Files.readAllLines(output);
        } finally {
            Config.setting.externalPlayerPath.set(previousPath);
            Config.setting.externalPlayerArgs.set(previousArgs);
        }
    }

    @Test
    void nonexistentExecutableReportsFailure() {
        String previousPath = Config.setting.externalPlayerPath.get();
        try {
            Config.setting.externalPlayerPath.set("C:/definitely/not/here/player.exe");
            ExternalPlayerService.LaunchResult result =
                    new ExternalPlayerService().launch("https://example.test/a.mp4");
            assertTrue(!result.success());
            assertTrue(result.message().contains("路径无效"));
        } finally {
            Config.setting.externalPlayerPath.set(previousPath);
        }
    }

    @Test
    void commandLineIsBuiltForAllSupportedKinds() {
        for (String exe : List.of("C:/a/mpv.exe", "C:/a/vlc.exe", "C:/a/PotPlayerMini64.exe", "C:/a/x.exe")) {
            List<String> command = ExternalPlayerService.resolveCommand(exe, "https://t/a.mp4", "");
            assertEquals(2, command.size());
            assertEquals(exe, command.get(0));
            assertEquals("https://t/a.mp4", command.get(1));
        }
    }
}
