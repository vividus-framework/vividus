/*
 * Copyright 2019-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.vividus.shell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.function.FailableBiConsumer;
import org.apache.commons.lang3.function.FailableFunction;
import org.apache.tika.utils.FileProcessResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.util.SetSystemProperty;
import org.mockito.MockedConstruction;
import org.vividus.shell.model.Shell;
import org.vividus.util.Sleeper;
import org.vividus.util.property.PropertyMappedCollection;

class ShellCommandExecutorTests
{
    private static final String COMMAND = "java -version";
    private static final String OS_NAME = "os.name";
    private static final String BASH = "bash";
    private static final String C = "-c";
    private static final String OUTPUT = "output";
    private static final String ERROR = "error";

    @Test
    @SetSystemProperty(key = OS_NAME, value = "Windows")
    void shouldRunCommandUsingPowershellForWindows() throws IOException, InterruptedException
    {
        testCommandRunUsing("powershell", "-Command");
    }

    @Test
    @SetSystemProperty(key = OS_NAME, value = "Mac OS")
    void shouldRunCommandUsingZshForIos() throws IOException, InterruptedException
    {
        testCommandRunUsing("zsh", C);
    }

    @Test
    @SetSystemProperty(key = OS_NAME, value = "Linux")
    void shouldRunCommandUsingBashForLinux() throws IOException, InterruptedException
    {
        testCommandRunUsing(BASH, C);
    }

    @Test
    @SetSystemProperty(key = OS_NAME, value = "LINUX")
    void shouldThrowAnExceptionWhenProcessExceedsTimeout() throws IOException, InterruptedException
    {
        mockProcessCreation(BASH, C, true, (commandExecutor, process) -> {
            when(process.getInputStream()).thenReturn(IOUtils.toInputStream(OUTPUT, StandardCharsets.UTF_8));
            InputStream errorStream = mock();
            when(errorStream.read(any(byte[].class), anyInt(), anyInt())).thenThrow(new IOException());
            when(process.getErrorStream()).thenReturn(errorStream);
            ProcessHandle processHandle = mock();
            when(process.toHandle()).thenReturn(processHandle);
            when(processHandle.isAlive()).thenReturn(true);
            when(processHandle.descendants()).thenAnswer(invocation -> Stream.empty());
            var exception = assertThrows(IllegalStateException.class, () -> commandExecutor.executeCommand(COMMAND));
            assertEquals("The command `java -version` execution is not finished in `PT0.001S`.%nError: ,%nOutput: %s"
                    .formatted(OUTPUT), exception.getMessage());
            verify(process, times(2)).destroyForcibly();
        });
    }

    @Test
    void shouldThrowAnExceptionOnMissingShell()
    {
        var commandExecutor = new ShellCommandExecutor(new PropertyMappedCollection<>(Map.of()), Optional.of(BASH));
        var exception = assertThrows(IllegalArgumentException.class, () -> commandExecutor.executeCommand(COMMAND));
        assertEquals("Unable to find the shell with key `%s`. Configured shells: []".formatted(BASH),
                exception.getMessage());
    }

    @Test
    void shouldRunCommandUsingProvidedShell() throws IOException, InterruptedException
    {
        var bash = "BASH";
        testCommandRunUsing(bash, C, e -> e.executeCommand(bash, COMMAND));
    }

    private void testCommandRunUsing(String shellName, String option) throws IOException, InterruptedException
    {
        testCommandRunUsing(shellName, option, e -> e.executeCommand(COMMAND));
    }

    private void testCommandRunUsing(String shellName, String option,
            FailableFunction<ShellCommandExecutor, FileProcessResult, IOException> test) throws IOException,
            InterruptedException
    {
        mockProcessCreation(shellName, option, false, (commandExecutor, process) -> {
            when(process.getInputStream()).thenReturn(IOUtils.toInputStream(OUTPUT, StandardCharsets.UTF_8));
            when(process.getErrorStream()).thenReturn(IOUtils.toInputStream(ERROR, StandardCharsets.UTF_8));
            when(process.exitValue()).thenReturn(1);
            ProcessHandle processHandle = mock();
            when(process.toHandle()).thenReturn(processHandle);

            FileProcessResult result = test.apply(commandExecutor);
            assertEquals(OUTPUT, result.getStdout());
            assertEquals(ERROR, result.getStderr());
            assertEquals(1, result.getExitValue());
        });
    }

    private void mockProcessCreation(String shellName, String option, boolean mockTimeout,
            FailableBiConsumer<ShellCommandExecutor, Process, IOException> test) throws IOException,
            InterruptedException
    {
        var shellToUse = new Shell();
        shellToUse.setExecutable(shellName);
        shellToUse.setOption(option);

        var shells = new PropertyMappedCollection<>(Map.of(shellName, shellToUse));

        var commandExecutor = new ShellCommandExecutor(shells, Optional.empty());
        commandExecutor.setProcessFinishWaitTimeout(Duration.ofMillis(1));

        Process process = mock();
        try (MockedConstruction<ProcessBuilder> constructedBuilder = mockConstruction(ProcessBuilder.class,
                (mock, context) -> {
                    when(mock.command(shellName, option, COMMAND)).thenReturn(mock);
                    when(mock.inheritIO()).thenReturn(mock);
                    when(mock.start()).thenReturn(process);
                }))
        {
            when(process.waitFor(eq(1L), argThat(tu -> {
                Sleeper.sleep(Duration.ofSeconds(1));
                return TimeUnit.MILLISECONDS == tu;
            }))).thenReturn(!mockTimeout);

            test.accept(commandExecutor, process);

            assertEquals(1, constructedBuilder.constructed().size());
        }
    }
}
