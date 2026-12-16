package com.shrimpfarm.app.backup;
// standards-exempt: JVM source-structural test; no Robolectric in this project.

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** 备份设置快照契约：随 DB 备份携带设置，且不包含凭据。 */
public class PrefsSnapshotTest {

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void snapshotWhitelistAndBlacklist() throws Exception {
        String src = read("src/main/java/com/shrimpfarm/app/backup/PrefsSnapshot.java");
        assertTrue(src.contains("app_prefs"));
        assertTrue(src.contains("MixCalcPrefs"));
        assertTrue(src.contains("alert_prefs"));
        assertTrue(src.contains("expert_voice"));
        assertFalse("must not snapshot supabase_auth", src.contains("supabase_auth"));
        assertTrue("must skip credential keys", src.contains("SKIP_KEYS"));
        assertTrue("must guard on skip list", src.contains("SKIP_KEYS.contains"));
        assertTrue(src.contains("saveToDb"));
        assertTrue(src.contains("restoreFromDb"));
        assertTrue(src.contains("_prefs_snapshot"));
    }

    @Test
    public void backupEntrypointsSaveSnapshotBeforePrepare() throws Exception {
        String local = read("src/main/java/com/shrimpfarm/app/backup/LocalBackupManager.java");
        String web = read("src/main/java/com/shrimpfarm/app/backup/WebDavManager.java");
        String bg = read("src/main/java/com/shrimpfarm/app/backup/BackgroundBackupManager.java");
        assertTrue(local.indexOf("PrefsSnapshot.saveToDb") < local.indexOf("DatabaseSnapshot.prepare"));
        assertTrue(web.indexOf("PrefsSnapshot.saveToDb") < web.indexOf("DatabaseSnapshot.prepare"));
        assertTrue(bg.indexOf("PrefsSnapshot.saveToDb") < bg.indexOf("DatabaseSnapshot.prepare"));
    }

    @Test
    public void restoreFlowAppliesSnapshot() throws Exception {
        String ui = read("src/main/java/com/shrimpfarm/app/backup/BackupActivity.java");
        assertTrue(ui.contains("PrefsSnapshot.restoreFromDb"));
    }
}
