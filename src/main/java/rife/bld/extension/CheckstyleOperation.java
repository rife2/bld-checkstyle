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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import rife.bld.BaseProject;
import rife.bld.dependencies.Dependency;
import rife.bld.dependencies.Repository;
import rife.bld.dependencies.Version;
import rife.bld.dependencies.VersionNumber;
import rife.bld.extension.checkstyle.OutputFormat;
import rife.bld.extension.tools.*;
import rife.bld.operations.AbstractProcessOperation;

import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Static code analysis operation using <a href="https://checkstyle.sourceforge.io/">Checkstyle</a>.
 * <p>
 * Provides a fluent API to configure and execute Checkstyle against Java source files.
 * <p>
 * Example usage:
 * <pre>
 * new CheckstyleOperation()
 *     .fromProject(project)
 *     .configurationFile("config/checkstyle.xml")
 *     .format(OutputFormat.XML)
 *     .outputPath("build/checkstyle.xml")
 *     .execute();
 * </pre>
 *
 * @author <a href="https://erik.thauvin.net">Erik C. Thauvin</a>
 * @since 1.0
 */
@SuppressFBWarnings(
        value = "EI_EXPOSE_REP",
        justification = "Builder pattern intentionally exposes mutable collections"
)
@NullMarked
public class CheckstyleOperation extends AbstractProcessOperation<CheckstyleOperation> {

    /**
     * The default Checkstyle version.
     * <p>
     * Currently: 14.6.0
     */
    public static final Version CHECKSTYLE_VERSION = new VersionNumber(14, 6, 0);

    private static final String EXCLUDE = "exclude";
    private static final String EXCLUDE_REGEX = "excludeRegex";
    private static final List<Repository> REPOSITORIES = List.of(Repository.MAVEN_CENTRAL);
    private static final String SOURCE_DIR = "sourceDir";
    private static final Logger logger = Logger.getLogger(CheckstyleOperation.class.getName());
    private final List<String> excludeRegex_ = new ArrayList<>();
    private final List<File> exclude_ = new ArrayList<>();
    private final Map<String, String> options_ = new HashMap<>();
    private final Set<File> sourceDir_ = new LinkedHashSet<>();
    private boolean defaultsInjected_;
    private @Nullable BaseProject project_;
    private List<Repository> repositories_ = REPOSITORIES;
    private Version version_ = CHECKSTYLE_VERSION;

    /**
     * Part of the {@link #execute} operation, constructs the command list to use for building the process.
     *
     * @return the list of command arguments
     * @throws NullPointerException if no project has been configured
     */
    @Override
    protected List<String> executeConstructProcessCommandList() {
        ObjectTools.requireNonNull(project_, "project");

        var args = new ArrayList<String>();

        // java
        args.add(javaTool());

        var sandbox = new Sandbox("bld-checkstyle", project_);
        var checkstyleDir = downloadCheckstyleDependency(sandbox);
        var jarList = new ArrayList<>(IOTools.findFilesByExtensions(checkstyleDir, ".jar"));

        // class path
        args.add("-cp");
        args.add(PathTools.joinClasspath(jarList));

        // main class
        args.add("com.puppycrawl.tools.checkstyle.Main");

        options_.forEach((k, v) -> {
            args.add(k);
            if (TextTools.isNotEmpty(v)) {
                args.add(v);
            }
        });

        if (!exclude_.isEmpty()) {
            for (var e : exclude_) {
                args.add("-e");
                args.add(e.getAbsolutePath());
            }
        }

        if (!excludeRegex_.isEmpty()) {
            excludeRegex_.forEach(e -> {
                args.add("-x");
                args.add(e);
            });
        }

        if (!sourceDir_.isEmpty()) {
            args.addAll(sourceDir_.stream().map(File::getAbsolutePath).toList());
        }

        if (!silent() && logger.isLoggable(Level.FINE)) {
            logger.fine(PathTools.formatCommandLine(args));
        }

        return args;
    }

    /**
     * Configures the operation from a {@link BaseProject}.
     * <p>
     * If no source directories have been set, the project's main and test Java
     * source directories are used. Calling any {@code sourceDir} method
     * afterward replaces those defaults. Calling this method again with a
     * different project while the defaults are still in effect replaces them
     * with the new project's source directories.
     *
     * @param project the project to configure from
     * @return this operation instance
     * @throws NullPointerException if {@code project} is {@code null}
     */
    @Override
    public CheckstyleOperation fromProject(BaseProject project) {
        project_ = ObjectTools.requireNonNull(project, "fromProject");
        if (defaultsInjected_ || sourceDir_.isEmpty()) {
            sourceDir_.clear();
            sourceDir_.addAll(List.of(project_.srcMainJavaDirectory(), project_.srcTestJavaDirectory()));
            defaultsInjected_ = true;
        }
        return this;
    }

    /**
     * Shows Abstract Syntax Tree (AST) branches that match the given XPath query.
     * Corresponds to the {@code -b} option.
     *
     * @param xPathQuery the non-blank XPath query
     * @return this operation instance
     * @throws NullPointerException     if {@code xPathQuery} is {@code null}
     * @throws IllegalArgumentException if {@code xPathQuery} is blank
     */
    public CheckstyleOperation branchMatchingXpath(String xPathQuery) {
        return opt("branch matching xpath", "-b", xPathQuery);
    }

    /**
     * Specifies the location of the Checkstyle configuration file.
     * <p>
     * The location can be a filesystem path or a name passed to
     * {@link ClassLoader#getResource(String) ClassLoader.getResource()}.
     * Corresponds to the {@code -c} option.
     *
     * @param file the configuration file path
     * @return this operation instance
     * @throws NullPointerException     if {@code file} is {@code null}
     * @throws IllegalArgumentException if {@code file} is blank
     */
    public CheckstyleOperation configurationFile(String file) {
        TextTools.requireNotBlank(file, "configurationFile");
        return optFile("configuration file", "-c", new File(file));
    }

    /**
     * Specifies the location of the Checkstyle configuration file.
     * Corresponds to the {@code -c} option.
     *
     * @param file the configuration file
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation configurationFile(File file) {
        ObjectTools.requireNonNull(file, "configurationFile");
        return optFile("configuration file", "-c", file);
    }

    /**
     * Specifies the location of the Checkstyle configuration file.
     * Corresponds to the {@code -c} option.
     *
     * @param file the configuration file path
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation configurationFile(Path file) {
        ObjectTools.requireNonNull(file, "configurationFile");
        return optFile("configuration file", "-c", file.toFile());
    }

    /**
     * Enables or disables debug logging for the Checkstyle utility.
     * Corresponds to the {@code -d} option.
     *
     * @param isDebug {@code true} to enable debug logging, {@code false} to disable
     * @return this operation instance
     */
    public CheckstyleOperation debug(boolean isDebug) {
        return optBool("-d", isDebug);
    }

    /**
     * Retrieves the list of files and directories excluded from analysis.
     *
     * @return a mutable list of excluded files
     * @since 1.1.0
     */
    public List<File> exclude() {
        return exclude_;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the paths to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is blank, or contains blank elements
     */
    public CheckstyleOperation exclude(String... paths) {
        TextTools.requireNotBlank(EXCLUDE, paths);
        exclude_.addAll(CollectionTools.combineStringsToFiles(paths));
        return this;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the files to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is empty
     */
    public CheckstyleOperation exclude(File... paths) {
        ObjectTools.requireNotEmpty(paths, EXCLUDE);
        exclude_.addAll(Arrays.asList(paths));
        return this;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the paths to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is empty
     */
    public CheckstyleOperation exclude(Path... paths) {
        ObjectTools.requireNotEmpty(paths, EXCLUDE);
        exclude_.addAll(CollectionTools.combinePathsToFiles(paths));
        return this;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the collection of files to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is empty
     */
    public CheckstyleOperation exclude(Collection<File> paths) {
        ObjectTools.requireNotEmpty(paths, EXCLUDE);
        exclude_.addAll(paths);
        return this;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the collection of paths to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is empty
     */
    public CheckstyleOperation excludePaths(Collection<Path> paths) {
        ObjectTools.requireNotEmpty(paths, EXCLUDE);
        exclude_.addAll(CollectionTools.combinePathsToFiles(paths));
        return this;
    }

    /**
     * Specifies directory or file patterns to exclude from Checkstyle analysis.
     *
     * @param patterns the regex patterns to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code patterns} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code patterns} is empty, or contains empty elements
     */
    public CheckstyleOperation excludeRegex(String... patterns) {
        TextTools.requireNotBlank(EXCLUDE_REGEX, patterns);
        excludeRegex_.addAll(Arrays.asList(patterns));
        return this;
    }

    /**
     * Specifies directory or file patterns to exclude from Checkstyle analysis.
     *
     * @param patterns the collection of regex patterns to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code patterns} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code patterns} is empty, or contains empty elements
     */
    public CheckstyleOperation excludeRegex(Collection<String> patterns) {
        TextTools.requireNotBlank(patterns, EXCLUDE_REGEX);
        excludeRegex_.addAll(patterns);
        return this;
    }

    /**
     * Retrieves the list of regex patterns excluded from analysis.
     *
     * @return a mutable list of exclude regex patterns
     */
    public List<String> excludeRegex() {
        return excludeRegex_;
    }

    /**
     * Specifies directories or files to exclude from Checkstyle analysis.
     *
     * @param paths the collection of path strings to exclude
     * @return this operation instance
     * @throws NullPointerException     if {@code paths} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code paths} is empty, or contains empty elements
     */
    public CheckstyleOperation excludeStrings(Collection<String> paths) {
        TextTools.requireNotBlank(paths, EXCLUDE);
        exclude_.addAll(CollectionTools.combineStringsToFiles(paths));
        return this;
    }

    /**
     * Allows ignored modules to be executed.
     * Corresponds to the {@code -E} option.
     *
     * @param isAllowIgnoreModules {@code true} to execute ignored modules, {@code false} to skip them
     * @return this operation instance
     */
    public CheckstyleOperation executeIgnoredModules(boolean isAllowIgnoreModules) {
        return optBool("-E", isAllowIgnoreModules);
    }

    /**
     * Specifies the output format for Checkstyle results.
     * Corresponds to the {@code -f} option.
     *
     * @param format the output format
     * @return this operation instance
     * @throws NullPointerException if {@code format} is {@code null}
     */
    @SuppressFBWarnings("STT_TOSTRING_STORED_IN_FIELD")
    public CheckstyleOperation format(OutputFormat format) {
        ObjectTools.requireNonNull(format, "format");
        options_.put("-f", format.toString());
        return this;
    }

    /**
     * Generates suppression XML files for checks and files.
     * Corresponds to the {@code -G} option.
     *
     * @param generateChecksAndFileSuppression {@code true} to generate suppression XML, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation generateChecksAndFileSuppression(boolean generateChecksAndFileSuppression) {
        return optBool("-G", generateChecksAndFileSuppression);
    }

    /**
     * Generates XPath suppression XML.
     * Corresponds to the {@code -g} option.
     *
     * @param xPathSuppression {@code true} to generate XPath suppression XML, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation generateXpathSuppression(boolean xPathSuppression) {
        return optBool("-g", xPathSuppression);
    }

    /**
     * Prints the Javadoc parse tree.
     * Corresponds to the {@code -j} option.
     *
     * @param isTree {@code true} to print the Javadoc tree, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation javadocTree(boolean isTree) {
        return optBool("-j", isTree);
    }

    /**
     * Returns the mutable map of command line options.
     * <p>
     * Modifying this map bypasses validation. Use with care. Intended for advanced
     * configuration and passing options not exposed by the fluent API.
     *
     * @return the mutable options map
     */
    public Map<String, String> options() {
        return options_;
    }

    /**
     * Sets the output file for Checkstyle results.
     * Corresponds to the {@code -o} option.
     *
     * @param file the output file path
     * @return this operation instance
     * @throws NullPointerException     if {@code file} is {@code null}
     * @throws IllegalArgumentException if {@code file} is blank
     */
    public CheckstyleOperation outputPath(String file) {
        TextTools.requireNotBlank(file, "outputPath");
        return optFile("output path", "-o", new File(file));
    }

    /**
     * Sets the output file for Checkstyle results.
     * Corresponds to the {@code -o} option.
     *
     * @param file the output file
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation outputPath(File file) {
        ObjectTools.requireNonNull(file, "outputPath");
        return optFile("output path", "-o", file);
    }

    /**
     * Sets the output file for Checkstyle results.
     * Corresponds to the {@code -o} option.
     *
     * @param file the output file path
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation outputPath(Path file) {
        ObjectTools.requireNonNull(file, "outputPath");
        return optFile("output path", "-o", file.toFile());
    }

    /**
     * Sets the properties file for Checkstyle.
     * Corresponds to the {@code -p} option.
     *
     * @param file the properties file path
     * @return this operation instance
     * @throws NullPointerException     if {@code file} is {@code null}
     * @throws IllegalArgumentException if {@code file} is blank
     */
    public CheckstyleOperation propertiesFile(String file) {
        TextTools.requireNotBlank(file, "propertiesFiles");
        return optFile("properties file", "-p", new File(file));
    }

    /**
     * Sets the properties file for Checkstyle.
     * Corresponds to the {@code -p} option.
     *
     * @param file the properties file
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation propertiesFile(File file) {
        ObjectTools.requireNonNull(file, "propertiesFile");
        return optFile("properties file", "-p", file);
    }

    /**
     * Sets the properties file for Checkstyle.
     * Corresponds to the {@code -p} option.
     *
     * @param file the properties file path
     * @return this operation instance
     * @throws NullPointerException if {@code file} is {@code null}
     */
    public CheckstyleOperation propertiesFile(Path file) {
        ObjectTools.requireNonNull(file, "propertiesFile");
        return optFile("properties file", "-p", file.toFile());
    }

    /**
     * Sets the repositories to resolve the Checkstyle dependency from.
     * <p>
     * Defaults to {@link Repository#MAVEN_CENTRAL}.
     *
     * @param repositories the repositories
     * @return this operation instance
     * @throws NullPointerException     if {@code repositories} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code repositories} is empty
     */
    public CheckstyleOperation repository(Collection<Repository> repositories) {
        ObjectTools.requireNotEmpty(repositories, "repositories");
        repositories_ = List.copyOf(repositories);
        return this;
    }

    /**
     * Sets the repositories to resolve the Checkstyle dependency from.
     * <p>
     * Defaults to {@link Repository#MAVEN_CENTRAL}.
     *
     * @param repositories the repositories
     * @return this operation instance
     * @throws NullPointerException     if {@code repositories} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code repositories} is empty
     */
    public CheckstyleOperation repository(Repository... repositories) {
        ObjectTools.requireNotEmpty(repositories, "repositories");
        repositories_ = Arrays.asList(repositories);
        return this;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the directory paths
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is blank, or contains blank elements
     */
    public CheckstyleOperation sourceDir(String... dirs) {
        TextTools.requireNotBlank(SOURCE_DIR, dirs);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(CollectionTools.combineStringsToFiles(dirs));
        return this;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the directories
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is empty
     */
    public CheckstyleOperation sourceDir(File... dirs) {
        ObjectTools.requireNotEmpty(dirs, SOURCE_DIR);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(Arrays.asList(dirs));
        return this;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the directory paths
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is empty
     */
    public CheckstyleOperation sourceDir(Path... dirs) {
        ObjectTools.requireNotEmpty(dirs, SOURCE_DIR);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(CollectionTools.combinePathsToFiles(dirs));
        return this;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the collection of directories
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is empty
     */
    public CheckstyleOperation sourceDir(Collection<File> dirs) {
        ObjectTools.requireNotEmpty(dirs, SOURCE_DIR);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(dirs);
        return this;
    }

    /**
     * Returns the set of source directories to analyze.
     * <p>
     * The returned set is mutable; direct mutation is not tracked by the fluent API.
     *
     * @return a mutable set of source directories
     */
    public Set<File> sourceDir() {
        return sourceDir_;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the collection of directory paths
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is empty
     */
    public CheckstyleOperation sourceDirPaths(Collection<Path> dirs) {
        ObjectTools.requireNotEmpty(dirs, SOURCE_DIR);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(CollectionTools.combinePathsToFiles(dirs));
        return this;
    }

    /**
     * Specifies source directories to analyze.
     *
     * @param dirs the collection of directory path strings
     * @return this operation instance
     * @throws NullPointerException     if {@code dirs} is {@code null} or contains {@code null} elements
     * @throws IllegalArgumentException if {@code dirs} is empty, or contains empty elements
     */
    public CheckstyleOperation sourceDirStrings(Collection<String> dirs) {
        TextTools.requireNotBlank(dirs, SOURCE_DIR);
        clearInjectedSourceDefaults();
        sourceDir_.addAll(CollectionTools.combineStringsToFiles(dirs));
        return this;
    }

    /**
     * Prints XPath suppressions for a specific line and column.
     * Corresponds to the {@code -s} option.
     *
     * @param line   the line number
     * @param column the column number
     * @return this operation instance
     * @throws IllegalArgumentException if {@code line} or {@code column} is negative
     */
    public CheckstyleOperation suppressionLineColumnNumber(int line, int column) {
        ObjectTools.requireNonNegative(line, "suppression line");
        ObjectTools.requireNonNegative(column, "suppression column");
        options_.put("-s", line + ":" + column);
        return this;
    }

    /**
     * Sets the tab width for column reporting.
     * <p>
     * Used only with the {@code -s} option. Defaults to 8 if not set.
     * Corresponds to the {@code -w} option.
     *
     * @param length the tab width, must not be negative
     * @return this operation instance
     * @throws IllegalArgumentException if {@code length} is negative
     */
    public CheckstyleOperation tabWidth(int length) {
        ObjectTools.requireNonNegative(length, "tabWidth");
        options_.put("-w", String.valueOf(length));
        return this;
    }

    /**
     * Prints the Abstract Syntax Tree without comments.
     * Corresponds to the {@code -t} option.
     *
     * @param isTree {@code true} to print the AST, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation tree(boolean isTree) {
        return optBool("-t", isTree);
    }

    /**
     * Prints the Abstract Syntax Tree with comment nodes included.
     * Corresponds to the {@code -T} option.
     *
     * @param isTree {@code true} to print the AST with comments, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation treeWithComments(boolean isTree) {
        return optBool("-T", isTree);
    }

    /**
     * Prints the Abstract Syntax Tree with Javadoc nodes included.
     * Corresponds to the {@code -J} option.
     *
     * @param isTree {@code true} to print the AST with Javadoc, {@code false} otherwise
     * @return this operation instance
     */
    public CheckstyleOperation treeWithJavadoc(boolean isTree) {
        return optBool("-J", isTree);
    }

    /**
     * Sets the Checkstyle version to use.
     * <p>
     * Default is {@link #CHECKSTYLE_VERSION}
     *
     * @param version the version
     * @return this operation instance
     * @throws NullPointerException if {@code version} is {@code null}
     * @see #version(String)
     * @see #version()
     * @since 1.3
     */
    public CheckstyleOperation version(Version version) {
        version_ = ObjectTools.requireNonNull(version, "version");
        return this;
    }

    /**
     * Sets the Checkstyle version to use.
     * <p>
     * Default is {@link #CHECKSTYLE_VERSION}
     *
     * @param version the version, e.g. {@code 10.21.4}
     * @return this operation instance
     * @throws NullPointerException     if {@code version} is {@code null}
     * @throws IllegalArgumentException if {@code version} is empty or blank
     * @see #version(Version)
     * @see #version()
     * @since 1.3
     */
    public CheckstyleOperation version(String version) {
        version_ = VersionNumber.parse(TextTools.requireNotBlank(version, "version"));
        return this;
    }


    /**
     * Retrieves the Checkstyle version.
     *
     * @return the version
     * @see #version(Version)
     * @see #version(String)
     */
    public Version version() {
        return version_;
    }

    private void clearInjectedSourceDefaults() {
        if (defaultsInjected_) {
            sourceDir_.clear();
            defaultsInjected_ = false;
        }
    }

    private Path downloadCheckstyleDependency(Sandbox sandbox) {
        var dependencies = List.of(
                new Dependency("com.puppycrawl.tools", "checkstyle", version_));
        return sandbox.downloadDependencies(dependencies, repositories_);
    }

    private CheckstyleOperation opt(String label, String key, String value) {
        TextTools.requireNotBlank(value, label);
        options_.put(key, value);
        return this;
    }

    private CheckstyleOperation optBool(String key, boolean enable) {
        if (enable) {
            options_.put(key, "");
        } else {
            options_.remove(key);
        }
        return this;
    }

    private CheckstyleOperation optFile(String label, String key, File file) {
        ObjectTools.requireNonNull(file, label);
        return opt(label, key, file.getAbsolutePath());
    }
}
