package com.ledger.config;

import ch.qos.logback.core.rolling.RollingFileAppender;

import java.io.File;

/**
 * 日志目录不可写时跳过文件输出，避免把进程拉死。
 */
public class OptionalRollingFileAppender<E> extends RollingFileAppender<E> {
    @Override
    public void start() {
        String filename = getFile();
        if (filename == null || filename.trim().isEmpty()) {
            addWarn("Skip file appender: empty path");
            return;
        }
        File file = new File(filename);
        File parent = file.getParentFile();
        if (parent != null) {
            if (!parent.exists() && !parent.mkdirs()) {
                addWarn("Skip file appender, cannot create directory " + parent.getAbsolutePath());
                return;
            }
            if (!parent.isDirectory() || !parent.canWrite()) {
                addWarn("Skip file appender, directory not writable " + parent.getAbsolutePath());
                return;
            }
        }
        super.start();
    }
}
