package com.shrimpfarm.app.finance;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * Android View construction cannot run under this project's JVM-only unit test setup
 * (no Robolectric), so the structural invariant is guarded statically: every form field
 * must be attached to the layout exactly once. A duplicate addView is what produced the
 * real-device "child already has a parent" crash in GenericExpenseDialog.build().
 */
public class GenericExpenseDialogLayoutTest {

    private static final String REL =
            "src/main/java/com/shrimpfarm/app/finance/GenericExpenseDialog.java";

    @Test
    public void eachFormViewIsAddedExactlyOnce() throws Exception {
        String src = new String(Files.readAllBytes(source().toPath()), StandardCharsets.UTF_8);
        for (String field : new String[]{"date", "sub", "payer", "amount", "remark"}) {
            assertEquals("field attached to layout more than once: " + field,
                    1, countOccurrences(src, "addView(f." + field));
        }
    }

    private static File source() {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, REL);
            if (candidate.isFile()) return candidate;
            candidate = new File(dir, "app/" + REL);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException("cannot locate " + REL);
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }
}
