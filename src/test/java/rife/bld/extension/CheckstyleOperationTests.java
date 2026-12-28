/*
 * Copyright 2023-2026 the original author or authors.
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

package rife.bld.extension;

import org.assertj.core.api.AutoCloseableSoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.NullSource;
import rife.bld.BaseProject;
import rife.bld.Project;
import rife.bld.dependencies.Repository;
import rife.bld.dependencies.Version;
import rife.bld.dependencies.VersionNumber;
import rife.bld.dependencies.exceptions.ArtifactNotFoundException;
import rife.bld.extension.checkstyle.OutputFormat;
import rife.bld.operations.exceptions.ExitStatusException;
import rife.bld.testing.BlankSource;
import rife.bld.testing.CouldFail;
import rife.bld.testing.LoggingExtension;
import rife.bld.testing.RetryTest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@ExtendWith(LoggingExtension.class)
@SuppressWarnings({"PMD.AvoidDuplicateLiterals", "PMD.ExcessiveImports"})
class CheckstyleOperationTests {

    private static final String ADD = "add";
    private static final String BAR = "bar";
    private static final String FOO = "foo";
    private static final String REMOVE = "remove";
    private static final String SRC_MAIN_JAVA = "src/main/java";
    private static final String SRC_TEST_JAVA = "src/test/java";

    @RegisterExtension
    @SuppressWarnings({"unused"})
    private static final LoggingExtension loggingExtension = new LoggingExtension(CheckstyleOperation.class.getName());

    private CheckstyleOperation newCheckstyleOperation() {
        return new CheckstyleOperation().fromProject(new TestProject());
    }

    @SuppressWarnings("PMD")
    static class TestProject extends BaseProject {

        TestProject() {
            workDirectory = new File("src/test/resources/TestProject");
            pkg = "com.example";
            name = "TestProject";
            version = version(0, 1, 0);

            autoDownloadPurge = true;

            repositories = List.of(Repository.MAVEN_CENTRAL, Repository.RIFE2_RELEASES);
        }
    }

    @Nested
    @DisplayName("Exclude Tests")
    class ExcludeTests {

        private static final String e = "-e ";
        private static final String x = "-x ";
        private final File srcMainJavaDir = new File(SRC_MAIN_JAVA);
        private final File srcTestJavaDir = new File(SRC_TEST_JAVA);

        @Test
        void exclude() {
            var op = newCheckstyleOperation().exclude(FOO, BAR);
            assertThat(op.exclude()).hasSize(2).contains(new File(FOO), new File(BAR));
        }

        @Test
        void excludeFromFileArray() {
            var op = newCheckstyleOperation().exclude(srcTestJavaDir, srcMainJavaDir);
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcTestJavaDir.getAbsolutePath()).contains(e + srcMainJavaDir.getAbsolutePath());
        }

        @Test
        void excludeFromFileList() {
            var op = newCheckstyleOperation()
                    .exclude(List.of(srcTestJavaDir, srcMainJavaDir));
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcTestJavaDir.getAbsolutePath()).contains(e + srcMainJavaDir.getAbsolutePath());
        }

        @Test
        void excludeFromPathArray() {
            var op = newCheckstyleOperation()
                    .exclude(srcTestJavaDir.toPath(), srcMainJavaDir.toPath());
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcTestJavaDir.getAbsolutePath()).contains(e + srcMainJavaDir.getAbsolutePath());
        }

        @Test
        void excludeFromPathList() {
            var op = newCheckstyleOperation()
                    .excludePaths(List.of(srcTestJavaDir.toPath(), srcMainJavaDir.toPath()));
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcTestJavaDir.getAbsolutePath()).contains(e + srcMainJavaDir.getAbsolutePath());
        }

        @Test
        void excludeFromStringArray() {
            var op = newCheckstyleOperation().exclude(SRC_MAIN_JAVA, SRC_TEST_JAVA);
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcTestJavaDir.getAbsolutePath()).contains(e + srcMainJavaDir.getAbsolutePath());
        }

        @Test
        void excludeFromStringList() {
            var op = newCheckstyleOperation()
                    .excludeStrings(List.of(SRC_MAIN_JAVA, SRC_TEST_JAVA));
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .contains(e + srcMainJavaDir.getAbsolutePath()).contains(e + srcTestJavaDir.getAbsolutePath());
        }

        @Test
        void excludeNonExistingPath() {
            var op = newCheckstyleOperation().exclude(FOO);
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .doesNotContain(e + FOO);
        }

        @Test
        void excludeNonExistingPaths() {
            var op = newCheckstyleOperation().exclude(FOO, BAR);
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .doesNotContain(e + FOO).doesNotContain(e + BAR);
        }

        @Test
        void excludeRegex() {
            var op = newCheckstyleOperation().excludeRegex(FOO, BAR);
            assertThat(op.excludeRegex()).hasSize(2).contains(FOO, BAR);
        }

        @Test
        void excludeRegexArray() {
            var op = newCheckstyleOperation().excludeRegex(FOO, BAR);
            assertThat(op.excludeRegex()).hasSize(2).contains(FOO, BAR);
            assertThat(String.join(" ", op.executeConstructProcessCommandList())).contains(x + FOO, x + BAR);
        }

        @Test
        void excludeRegexFromList() {
            var op = newCheckstyleOperation().excludeRegex(List.of(FOO, BAR));
            assertThat(String.join(" ", op.executeConstructProcessCommandList())).contains(x + FOO, x + BAR);
        }
    }

    @Nested
    @DisplayName("Execute Tests")
    class ExecuteTests {

        private static final byte[] AUDIT_PREFIX = "Starting audit...".getBytes(StandardCharsets.UTF_8);

        boolean ensureStartsWithAudit(File file) throws IOException {
            try (var in = Files.newInputStream(file.toPath())) {
                return Arrays.equals(in.readNBytes(AUDIT_PREFIX.length), AUDIT_PREFIX);
            }
        }

        @Test
        void execute() throws Exception {
            var tmpFile = File.createTempFile("checkstyle-google", ".txt");
            tmpFile.deleteOnExit();
            var op = newCheckstyleOperation()
                    .configurationFile(Path.of("src/test/resources/google_checks.xml"))
                    .outputPath(tmpFile.toPath());
            assertThatCode(op::execute).doesNotThrowAnyException();
            assertThat(tmpFile).as("tmp file should exist").exists();
            assertThat(ensureStartsWithAudit(tmpFile)).isTrue();
        }

        @Test
        void executeConstructProcessCommandList() {
            var op = newCheckstyleOperation()
                    .configurationFile("config/checkstyle.xml")
                    .branchMatchingXpath("xpath")
                    .propertiesFile("config/checkstyle.properties")
                    .debug(true)
                    .executeIgnoredModules(true);
            assertThat(String.join(" ", op.executeConstructProcessCommandList()))
                    .startsWith("java -cp ")
                    .endsWith(
                            "com.puppycrawl.tools.checkstyle.Main " +
                                    "-p " + new File("config/checkstyle.properties").getAbsolutePath() + " " +
                                    "-b xpath " +
                                    "-c " + new File("config/checkstyle.xml").getAbsolutePath() + " " +
                                    "-d -E " +
                                    new File("src/test/resources/TestProject", SRC_MAIN_JAVA).getAbsolutePath()
                                    + " " +
                                    new File("src/test/resources/TestProject", SRC_TEST_JAVA).getAbsolutePath());
        }

        @Test
        void executeConstructProcessCommandListClasspathEndsWithJars() {
            var args = newCheckstyleOperation().executeConstructProcessCommandList();
            var cpIndex = args.indexOf("-cp");
            assertThat(cpIndex).as("-cp flag should be present").isGreaterThanOrEqualTo(0);

            var classpath = args.get(cpIndex + 1);
            assertThat(classpath).as("classpath should not be blank").isNotBlank();

            for (var entry : classpath.split(File.pathSeparator)) {
                assertThat(entry).as("classpath entry should resolve to a jar").endsWith(".jar");
            }
        }

        @Test
        @SuppressWarnings("PMD.DoubleBraceInitialization")
        void executeConstructProcessCommandListDoesNotUseProjectScope() {
            var project = new BaseProject() {
                {
                    workDirectory = new File("src/test/resources/TestProject");
                    pkg = "com.example";
                    name = "NoScopeProject";
                    version = version(0, 1, 0);
                    repositories = List.of(Repository.MAVEN_CENTRAL);
                }
            };

            var op = new CheckstyleOperation().fromProject(project);
            var command = String.join(" ", op.executeConstructProcessCommandList());
            assertThat(command)
                    .contains("com.puppycrawl.tools.checkstyle.Main")
                    .contains("checkstyle");
        }

        @Test
        void executeConstructProcessCommandListIncludesCheckstyleJar() {
            var op = newCheckstyleOperation();
            var command = String.join(" ", op.executeConstructProcessCommandList());
            assertThat(command)
                    .as("classpath should be present")
                    .contains("-cp")
                    .as("classpath should contain the resolved Checkstyle jar")
                    .contains("checkstyle");
        }

        @Test
        void executeConstructProcessCommandListUsesCustomVersion() {
            var op = newCheckstyleOperation().version("10.12.0");
            var command = String.join(" ", op.executeConstructProcessCommandList());
            assertThat(command)
                    .as("command should reference the custom Checkstyle version")
                    .contains("10.12.0");
        }

        @Test
        void executeIgnoredModules() {
            var op = newCheckstyleOperation().executeIgnoredModules(true);
            assertThat(op.options().containsKey("-E")).as(ADD).isTrue();
            op = op.executeIgnoredModules(false);
            assertThat(op.options().containsKey("-E")).as(REMOVE).isFalse();
        }

        @Test
        void executeNoProject() {
            var op = new CheckstyleOperation();
            assertThatCode(op::execute).isInstanceOf(NullPointerException.class);
        }

        @RetryTest(delay = 5, withExceptions = IOException.class)
        void executeSunChecks(@TempDir Path tempDir) throws IOException {
            var tmpFile = tempDir.resolve("checkstyle-sun.txt");
            var tmpRule = tempDir.resolve("sun_checks.xml");

            fetchRule(
                    "sun_checks.xml",
                    tmpRule
            );

            var op = newCheckstyleOperation()
                    .sourceDir(SRC_MAIN_JAVA, SRC_TEST_JAVA)
                    .configurationFile(tmpRule)
                    .outputPath(tmpFile);
            assertThatCode(op::execute).isInstanceOf(ExitStatusException.class);
            assertThat(ensureStartsWithAudit(tmpFile.toFile())).isTrue();
        }

        @RetryTest(delay = 5, withExceptions = IOException.class)
        void executeWithSandboxRepositories(@TempDir Path tempDir) throws IOException {
            var tmpFile = tempDir.resolve("checkstyle-google-mirror.txt");
            var tmpRule = tempDir.resolve("google_checks.xml");

            fetchRule(
                    "google_checks.xml",
                    tmpRule
            );

            var op = newCheckstyleOperation()
                    .configurationFile(tmpRule)
                    .repository(List.of(Repository.GOOGLE_MAVEN_CENTRAL, Repository.MAVEN_CENTRAL))
                    .outputPath(tmpFile);
            assertThatCode(op::execute).doesNotThrowAnyException();
            assertThat(tmpFile).as("tmp file should exist").exists();
            assertThat(ensureStartsWithAudit(tmpFile.toFile())).isTrue();
        }

        @Test
        @CouldFail(withExceptions = ArtifactNotFoundException.class)
        void executeWithSandboxRepositoryMirror() throws Exception {
            var tmpFile = File.createTempFile("checkstyle-google-mirror", ".txt");
            tmpFile.deleteOnExit();
            var op = newCheckstyleOperation()
                    .configurationFile(Path.of("src/test/resources/google_checks.xml"))
                    .repository(Repository.GOOGLE_MAVEN_CENTRAL)
                    .outputPath(tmpFile.toPath());
            op.execute();
            assertThat(tmpFile).as("tmp file should exist").exists();
            assertThat(ensureStartsWithAudit(tmpFile)).isTrue();
        }

        void fetchRule(String rule, Path file) throws IOException {
            try (InputStream in = URI.create(
                    "https://raw.githubusercontent.com/checkstyle/checkstyle/refs/heads/master/src/main/resources/"
                            + rule).toURL().openStream()) {
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    @Nested
    @DisplayName("Options Tests")
    class OptionsTests {

        @Test
        void branchMatchingXpath() {
            var op = newCheckstyleOperation().branchMatchingXpath(FOO);
            assertThat(op.options().get("-b")).isEqualTo(FOO);
        }

        @Test
        @EnabledOnOs(OS.LINUX)
        @SuppressWarnings("PMD.ControlFlowInTest")
        void checkAllParameters() throws IOException {
            var args = Files.readAllLines(Paths.get("src", "test", "resources", "checkstyle-args.txt"));

            assertThat(args).isNotEmpty();

            var params = newCheckstyleOperation()
                    .branchMatchingXpath("xpath")
                    .debug(true)
                    .configurationFile(new File("config"))
                    .exclude(SRC_MAIN_JAVA)
                    .excludeRegex("regex")
                    .executeIgnoredModules(true)
                    .format(OutputFormat.XML)
                    .generateXpathSuppression(true)
                    .generateChecksAndFileSuppression(true)
                    .javadocTree(true)
                    .outputPath(new File("optionPath"))
                    .propertiesFile(new File("properties"))
                    .suppressionLineColumnNumber(12, 4)
                    .tabWidth(1)
                    .tree(true)
                    .treeWithComments(true)
                    .treeWithJavadoc(true)
                    .executeConstructProcessCommandList();

            try (var softly = new AutoCloseableSoftAssertions()) {
                for (var arg : args) {
                    var found = false;
                    for (var param : params) {
                        if (param.startsWith(arg)) {
                            found = true;
                            break;
                        }
                    }
                    softly.assertThat(found).as("%s not found.", arg).isTrue();
                }
            }
        }

        @Test
        void configurationFile() {
            var op = newCheckstyleOperation().configurationFile(FOO);
            assertThat(op.options().get("-c")).isEqualTo(new File(FOO).getAbsolutePath());
        }

        @Test
        void debug() {
            var op = newCheckstyleOperation().debug(true);
            assertThat(op.options().containsKey("-d")).as(ADD).isTrue();
            op = op.debug(false);
            assertThat(op.options().containsKey("-d")).as(REMOVE).isFalse();
        }

        @Test
        void format() {
            var op = newCheckstyleOperation().format(OutputFormat.XML);
            assertThat(op.options().get("-f")).isEqualTo("xml");
        }

        @Test
        void generateChecksAndFileSuppression() {
            var op = newCheckstyleOperation().generateChecksAndFileSuppression(true);
            assertThat(op.options().containsKey("-G")).as(ADD).isTrue();
            op = op.generateChecksAndFileSuppression(false);
            assertThat(op.options().containsKey("-G")).as(REMOVE).isFalse();
        }

        @Test
        void generateXpathSuppression() {
            var op = newCheckstyleOperation().generateXpathSuppression(true);
            assertThat(op.options().containsKey("-g")).as(ADD).isTrue();
            op = op.generateXpathSuppression(false);
            assertThat(op.options().containsKey("-g")).as(REMOVE).isFalse();
        }

        @Test
        void javadocTree() {
            var op = newCheckstyleOperation().javadocTree(true);
            assertThat(op.options().containsKey("-j")).as(ADD).isTrue();
            op = op.javadocTree(false);
            assertThat(op.options().containsKey("-j")).as(REMOVE).isFalse();
        }

        @Test
        void outputPath() {
            var op = newCheckstyleOperation().outputPath(FOO);
            assertThat(op.options().get("-o")).isEqualTo(new File(FOO).getAbsolutePath());
        }

        @Test
        void propertiesFile() {
            var foo = new File("foo");
            var op = newCheckstyleOperation().propertiesFile(FOO);
            assertThat(op.options().get("-p")).isEqualTo(foo.getAbsolutePath());

            op = op.propertiesFile(foo.toPath());
            assertThat(op.options().get("-p")).isEqualTo(foo.getAbsolutePath());
        }

        @Test
        void suppressionLineColumnNumber() {
            var op = newCheckstyleOperation().suppressionLineColumnNumber(12, 6);
            assertThat(op.options().get("-s")).isEqualTo(12 + ":" + 6);
        }

        @Test
        void tabWith() {
            var op = newCheckstyleOperation().tabWidth(9);
            assertThat(op.options().get("-w")).isEqualTo("9");
        }

        @Test
        void tree() {
            var op = newCheckstyleOperation().tree(true);
            assertThat(op.options().containsKey("-t")).as(ADD).isTrue();
            op = op.tree(false);
            assertThat(op.options().containsKey("-t")).as(REMOVE).isFalse();
        }

        @Test
        void treeWithComments() {
            var op = newCheckstyleOperation().treeWithComments(true);
            assertThat(op.options().containsKey("-T")).as(ADD).isTrue();
            op = op.treeWithComments(false);
            assertThat(op.options().containsKey("-T")).as(REMOVE).isFalse();
        }

        @Test
        void treeWithJavadoc() {
            var op = newCheckstyleOperation().treeWithJavadoc(true);
            assertThat(op.options().containsKey("-J")).as(ADD).isTrue();
            op = op.treeWithJavadoc(false);
            assertThat(op.options().containsKey("-J")).as(REMOVE).isFalse();
        }

        @Nested
        @DisplayName("Source Dir Tests")
        class SourceDirTests {

            private final File bar = new File(BAR);
            private final File foo = new File(FOO);

            @Test
            void sourceDirFromFileArray() {
                var op = new CheckstyleOperation()
                        .sourceDir(foo, bar)
                        .fromProject(new Project());
                assertThat(op.sourceDir()).as("File...").hasSize(2).contains(foo, bar);
            }

            @Test
            void sourceDirFromFileList() {
                var op = new CheckstyleOperation()
                        .sourceDir(List.of(foo, bar))
                        .fromProject(new Project());
                assertThat(op.sourceDir()).as("List(File...)").hasSize(2).contains(foo, bar);
            }

            @Test
            void sourceDirFromPathArray() {
                var op = new CheckstyleOperation()
                        .sourceDir(foo.toPath(), bar.toPath())
                        .fromProject(new BaseProject());
                assertThat(op.sourceDir()).as("Path...").hasSize(2).contains(foo, bar);
            }

            @Test
            void sourceDirFromPathList() {
                var op = new CheckstyleOperation()
                        .sourceDirPaths(List.of(foo.toPath(), bar.toPath()))
                        .fromProject(new Project());
                assertThat(op.sourceDir()).as("List(Path...)").hasSize(2).contains(foo, bar);
            }

            @Test
            void sourceDirFromStringArray() {
                var op = new CheckstyleOperation()
                        .sourceDir("foo", "bar")
                        .fromProject(new Project());
                assertThat(op.sourceDir()).as("String...").hasSize(2).contains(foo, bar);
            }

            @Test
            void sourceDirFromStringList() {
                var op = new CheckstyleOperation()
                        .sourceDirStrings(List.of(FOO, BAR))
                        .fromProject(new Project());
                assertThat(op.sourceDir()).as("List(String...)").hasSize(2).contains(foo, bar);
            }
        }
    }

    @Nested
    @DisplayName("Validation Tests")
    @SuppressWarnings("DataFlowIssue")
    class ValidationTests {

        @ParameterizedTest
        @BlankSource
        void branchMatchingXpathWithEmpty(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().branchMatchingXpath(arg))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void branchMatchingXpathWithNull() {
            assertThatThrownBy(() -> new CheckstyleOperation().branchMatchingXpath(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest
        @BlankSource
        void configurationFileWithEmpty(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().configurationFile(arg))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void configurationFileWithNull() {
            assertThatThrownBy(() -> new CheckstyleOperation().configurationFile((File) null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().configurationFile((Path) null))
                    .isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest
        @EmptySource
        void excludeRegexWithEmpty(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex(arg))
                    .as("varargs with empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex("foo", arg))
                    .as("array has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex(List.of("foo", arg)))
                    .as("list has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex(List.of()))
                    .as("list is empty").isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @NullSource
        void excludeRegexWithNull(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex(arg))
                    .as("varargs with null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex("foo", arg))
                    .as("array has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex(List.of("foo", arg)))
                    .as("list has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex((String[]) null))
                    .as("array is null").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeRegex((Collection<String>) null))
                    .as("collection is null").isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest
        @EmptySource
        void excludeWithEmpty(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().exclude(arg))
                    .as("varargs with empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().exclude("foo", arg))
                    .as("array has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeStrings(List.of("foo", arg)))
                    .as("list has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeStrings(List.of()))
                    .as("list is empty").isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @NullSource
        void excludeWithNull(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().exclude(arg))
                    .as("varargs with null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().exclude("foo", arg))
                    .as("array has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().excludeStrings(List.of("foo", arg)))
                    .as("list has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().exclude((File[]) null))
                    .as("array is null").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().exclude((Collection<File>) null))
                    .as("collection is null").isInstanceOf(NullPointerException.class);
        }

        @Test
        void fromProjectWithNull() {
            assertThatThrownBy(() -> new CheckstyleOperation().fromProject(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void outputPathWithNull() {
            assertThatThrownBy(() -> new CheckstyleOperation().outputPath((File) null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().outputPath((Path) null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().outputPath((String) null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void propertiesFileWithNull() {
            assertThatThrownBy(() -> new CheckstyleOperation().propertiesFile((File) null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().propertiesFile((Path) null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().propertiesFile((String) null))
                    .isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest
        @EmptySource
        void sourceDirWithEmpty(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir(arg))
                    .as("varargs with empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir("foo", arg))
                    .as("array has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDirStrings(List.of("foo", arg)))
                    .as("list has empty element").isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDirStrings(List.of()))
                    .as("list is empty").isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @NullSource
        void sourceDirWithNull(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir(arg))
                    .as("varargs with null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir("foo", arg))
                    .as("array has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDirStrings(List.of("foo", arg)))
                    .as("list has null element").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir((File[]) null))
                    .as("array is null").isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CheckstyleOperation().sourceDir((Collection<File>) null))
                    .as("collection is null").isInstanceOf(NullPointerException.class);
        }

        @Test
        void suppressionLineColumnNumberWithNegative() {
            assertThatThrownBy(() -> new CheckstyleOperation().suppressionLineColumnNumber(-1, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("line");
            assertThatThrownBy(() -> new CheckstyleOperation().suppressionLineColumnNumber(0, -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("column");
        }

        @Test
        void tabWidthWithNegative() {
            assertThatThrownBy(() -> new CheckstyleOperation().tabWidth(-1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("tabWidth");
        }
    }

    @Nested
    @DisplayName("Version Tests")
    class VersionTests {

        @Test
        void checkstyleVersionConstant() {
            assertThat(CheckstyleOperation.CHECKSTYLE_VERSION)
                    .as("default version constant")
                    .isNotNull();
            assertThat(CheckstyleOperation.CHECKSTYLE_VERSION.toString())
                    .as("default version should be non-blank")
                    .isNotBlank();
        }

        @Test
        void defaultVersion() {
            var op = newCheckstyleOperation();
            assertThat(op.version())
                    .as("default version should match the public constant")
                    .isEqualTo(CheckstyleOperation.CHECKSTYLE_VERSION);
        }

        @Test
        void versionFromString() {
            var op = newCheckstyleOperation().version("10.12.0");
            assertThat(op.version().toString()).isEqualTo("10.12.0");
        }

        @Test
        void versionFromVersionObject() {
            var version = VersionNumber.parse("10.12.0");
            var op = newCheckstyleOperation().version(version);
            assertThat(op.version()).isSameAs(version);
        }

        @Test
        void versionOverwritesPreviousValue() {
            var op = newCheckstyleOperation()
                    .version("10.12.0")
                    .version("10.21.4");
            assertThat(op.version().toString()).isEqualTo("10.21.4");
        }

        @ParameterizedTest
        @BlankSource
        void versionWithBlank(String arg) {
            assertThatThrownBy(() -> new CheckstyleOperation().version(arg))
                    .as("blank version string")
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @SuppressWarnings("DataFlowIssue")
        void versionWithNullString() {
            assertThatThrownBy(() -> new CheckstyleOperation().version((String) null))
                    .as("null version string")
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @SuppressWarnings("DataFlowIssue")
        void versionWithNullVersionObject() {
            assertThatThrownBy(() -> new CheckstyleOperation().version((Version) null))
                    .as("null Version")
                    .isInstanceOf(NullPointerException.class);
        }
    }
}