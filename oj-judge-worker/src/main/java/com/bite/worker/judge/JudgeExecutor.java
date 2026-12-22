package com.bite.worker.judge;

import com.bite.common.core.enums.JudgeVerdict;
import com.bite.common.mq.message.JudgeRunTaskMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * 判题核心：在本进程所在容器内直接编译、运行、比对，不依赖 docker。
 */
@Component
public class JudgeExecutor {

    private static final Logger log = LoggerFactory.getLogger(JudgeExecutor.class);
    private static final long MIN_HEAP_KB = 16384L;

    public JudgeOutcome judge(JudgeRunTaskMessage task) {
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("oj-worker-");
            Path source = workDir.resolve("Main.java");
            Path input = workDir.resolve("input.txt");
            Path expected = workDir.resolve("expected.txt");
            Path classes = Files.createDirectories(workDir.resolve("classes"));

            String code = (task.getUserCode() == null ? "" : task.getUserCode())
                    + "\n\n" + (task.getMainMethod() == null ? "" : task.getMainMethod());
            Files.writeString(source, code, StandardCharsets.UTF_8);
            Files.writeString(input, task.getTestInput() == null ? "" : task.getTestInput(), StandardCharsets.UTF_8);
            Files.writeString(expected, task.getExpectedOutput() == null ? "" : task.getExpectedOutput(), StandardCharsets.UTF_8);

            long timeoutMs = task.getTimeLimitMs() > 0 ? task.getTimeLimitMs() : 5000L;
            long compileTimeoutMs = 3_000L;

            ProcessResult compile = exec(compileTimeoutMs, workDir,
                    "javac", "-encoding", "UTF-8", "-d", classes.toString(), source.toString());
            if (compile.timedOut) {
                return new JudgeOutcome(JudgeVerdict.TIME_LIMIT.getCode(), "编译超时");
            }
            if (compile.exitCode != 0) {
                return new JudgeOutcome(JudgeVerdict.COMPILE_ERROR.getCode(), compile.output, compile.output);
            }

            ProcessResult run = execWithInput(timeoutMs, workDir, input,
                    "java", "-Xmx" + heapKb(task.getSpaceLimitKb()) + "k",
                    "-cp", classes.toString(), "Main");
            if (run.timedOut) {
                return new JudgeOutcome(JudgeVerdict.TIME_LIMIT.getCode(), "运行超时", run.output);
            }
            if (run.exitCode != 0) {
                return new JudgeOutcome(JudgeVerdict.RUNTIME_ERROR.getCode(), run.output, run.output);
            }

            String expectedText = Files.readString(expected);
            if (compare(expectedText, run.output)) {
                return new JudgeOutcome(JudgeVerdict.ACCEPTED.getCode(), "通过", run.output);
            }
            return new JudgeOutcome(JudgeVerdict.WRONG_ANSWER.getCode(), "答案错误", run.output);
        } catch (IOException e) {
            log.error("judge io error", e);
            return new JudgeOutcome(JudgeVerdict.INTERNAL_ERROR.getCode(), "判题机异常: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new JudgeOutcome(JudgeVerdict.INTERNAL_ERROR.getCode(), "判题被中断");
        } finally {
            cleanup(workDir);
        }
    }

    private ProcessResult exec(long timeoutMs, Path dir, String... cmd) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(dir.toFile());
        pb.redirectErrorStream(true);
        return await(pb.start(), timeoutMs);
    }

    private ProcessResult execWithInput(long timeoutMs, Path dir, Path input, String... cmd) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(dir.toFile());
        pb.redirectErrorStream(true);
        pb.redirectInput(input.toFile());
        return await(pb.start(), timeoutMs);
    }

    private ProcessResult await(Process process, long timeoutMs) throws IOException, InterruptedException {
        boolean finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        String output = readAll(process.getInputStream());
        if (!finished) {
            process.destroyForcibly();
            return new ProcessResult(-1, output, true);
        }
        return new ProcessResult(process.exitValue(), output, false);
    }

    private String readAll(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    private long heapKb(long spaceLimitKb) {
        return Math.max(spaceLimitKb, MIN_HEAP_KB);
    }

    private boolean compare(String expected, String actual) {
        if (expected == null && actual == null) {
            return true;
        }
        if (expected == null || actual == null) {
            return false;
        }
        String ne = expected.trim().replaceAll("\\s+", " ");
        String na = actual.trim().replaceAll("\\s+", " ");
        return ne.equals(na);
    }

    private void cleanup(Path workDir) {
        if (workDir == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(workDir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException e) {
            log.warn("cleanup failed: {}", workDir, e);
        }
    }

    private static class ProcessResult {
        final int exitCode;
        final String output;
        final boolean timedOut;

        ProcessResult(int exitCode, String output, boolean timedOut) {
            this.exitCode = exitCode;
            this.output = output;
            this.timedOut = timedOut;
        }
    }
}
