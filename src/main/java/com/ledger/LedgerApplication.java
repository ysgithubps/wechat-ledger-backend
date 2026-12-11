package com.ledger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

import java.io.File;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

@SpringBootApplication
public class LedgerApplication {
    private static final Logger log = LoggerFactory.getLogger(LedgerApplication.class);

    public static void main(String[] args) {
        File logDir = resolveLogDir(args);
        System.setProperty("logging.file.path", logDir.getAbsolutePath());
        SpringApplication.run(LedgerApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady(ApplicationReadyEvent event) {
        Environment env = event.getApplicationContext().getEnvironment();
        String profile = String.join(",", env.getActiveProfiles());
        if (profile.isEmpty()) {
            profile = "default";
        }
        log.info("台账服务启动完成，profile={}，端口={}，日志目录={}",
                profile,
                env.getProperty("server.port"),
                System.getProperty("logging.file.path"));
    }

    static File resolveLogDir(String[] args) {
        boolean test = isTestProfile(args);
        String folder = test ? "logs-test" : "logs";
        List<File> candidates = new ArrayList<File>();
        File jarDir = jarDirectory();
        if (jarDir != null) {
            candidates.add(new File(jarDir, folder));
        }
        candidates.add(new File(System.getProperty("user.dir"), folder));
        candidates.add(new File(System.getProperty("user.home"), "ledger-" + folder));
        candidates.add(new File(System.getProperty("java.io.tmpdir"), "ledger-" + folder));
        for (File dir : candidates) {
            if (ensureWritableDir(dir)) {
                return dir;
            }
        }
        return candidates.get(candidates.size() - 1);
    }

    private static boolean isTestProfile(String[] args) {
        String fromEnv = System.getenv("SPRING_PROFILES_ACTIVE");
        if (fromEnv != null && containsTest(fromEnv)) {
            return true;
        }
        String fromProp = System.getProperty("spring.profiles.active");
        if (fromProp != null && containsTest(fromProp)) {
            return true;
        }
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg == null) {
                    continue;
                }
                if (arg.startsWith("--spring.profiles.active=")) {
                    return containsTest(arg.substring("--spring.profiles.active=".length()));
                }
                if ("--spring.profiles.active".equals(arg) && i + 1 < args.length) {
                    return containsTest(args[i + 1]);
                }
            }
        }
        return false;
    }

    private static boolean containsTest(String value) {
        String[] parts = value.split(",");
        for (String part : parts) {
            if ("test".equalsIgnoreCase(part.trim())) {
                return true;
            }
        }
        return false;
    }

    private static File jarDirectory() {
        try {
            URL location = LedgerApplication.class.getProtectionDomain().getCodeSource().getLocation();
            if (location == null) {
                return null;
            }
            File file = new File(location.toURI());
            if (file.isFile()) {
                return file.getParentFile();
            }
            return file;
        } catch (Exception ignored) {
            try {
                URL location = LedgerApplication.class.getProtectionDomain().getCodeSource().getLocation();
                if (location == null) {
                    return null;
                }
                return new File(URI.create(location.toString())).getParentFile();
            } catch (Exception e) {
                return null;
            }
        }
    }

    private static boolean ensureWritableDir(File dir) {
        if (dir == null) {
            return false;
        }
        if (!dir.exists() && !dir.mkdirs()) {
            return false;
        }
        return dir.isDirectory() && dir.canWrite();
    }
}
