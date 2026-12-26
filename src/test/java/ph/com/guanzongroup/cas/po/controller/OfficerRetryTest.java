package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;

/**
 * After an approving officer signs in, the matrix approval is recorded for that
 * officer, not for the signed-in user again (the old code passed
 * poGRider.getUserID(), so an officer could never approve; fixed 2026-12-26).
 * A source check: the controllers are too large to run here without a database.
 */
public class OfficerRetryTest {

    /** The officer's ID is read, then (after comments only) the matrix approval is recorded. */
    private static final Pattern RETRY = Pattern.compile(
            "String lsUserIDxx = poJSON\\.get\\(\"sUserIDxx\"\\)\\.toString\\(\\);\\s*(?://[^\\n]*\\s*)*"
            + "poJSON = MatrixAuth\\.authorize\\(poGRider, \\w+, [^;]*?, ([^;]*?)\\);");

    @Test
    public void everyOfficerRetryUsesTheOfficersId() throws IOException {
        List<Path> laFiles;
        try (Stream<Path> loWalk = Files.walk(Paths.get("src", "main", "java", "ph", "com", "guanzongroup", "cas", "po", "controller"))) {
            laFiles = loWalk.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
        assertFalse(laFiles.isEmpty());

        int lnRetries = 0;
        List<String> laWrong = new ArrayList<>();
        for (Path loFile : laFiles) {
            Matcher loMatch = RETRY.matcher(new String(Files.readAllBytes(loFile), StandardCharsets.UTF_8));
            while (loMatch.find()) {
                lnRetries++;
                if (!"lsUserIDxx".equals(loMatch.group(1).trim())) {
                    laWrong.add(loFile.getFileName() + ": " + loMatch.group(1));
                }
            }
        }
        assertTrue("no officer retry found: the check no longer matches the code", lnRetries > 0);
        assertTrue(laWrong.toString(), laWrong.isEmpty());
    }

    @Test
    public void theCheckSeesAWrongRetry() {
        String lsWrong = "String lsUserIDxx = poJSON.get(\"sUserIDxx\").toString();\n"
                + "            //check if current user is authorized\n"
                + "            poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get(\"sAuthType\"), poGRider.getUserID());";
        Matcher loMatch = RETRY.matcher(lsWrong);
        assertTrue(loMatch.find());
        assertTrue("poGRider.getUserID()".equals(loMatch.group(1)));
    }
}
