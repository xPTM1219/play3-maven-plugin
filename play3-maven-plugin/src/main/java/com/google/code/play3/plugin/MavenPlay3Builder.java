/*
 * Copyright 2013-2026 Grzegorz Slowikowski (gslowikowski at gmail dot com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package com.google.code.play3.plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.maven.cli.event.ExecutionEventLogger;
import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenExecutionRequest;
import org.apache.maven.execution.MavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.lifecycle.LifecycleExecutor;
import org.apache.maven.model.Resource;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.PluginExecutionException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;

import org.codehaus.plexus.PlexusContainer;
import org.codehaus.plexus.util.DirectoryScanner;

import com.google.code.play3.provider.api.Play3BuildError;
import com.google.code.play3.provider.api.Play3BuildException;
import com.google.code.play3.provider.api.Play3BuildFailure;
import com.google.code.play3.provider.api.Play3Builder;

import com.google.code.play3.spm.routes.Play3RoutesGeneratedSource;
import com.google.code.play3.spm.routes.Play3RoutesSourcePositionMapper;
import com.google.code.play3.spm.template.Play3TemplateGeneratedSource;
import com.google.code.play3.spm.template.Play3TemplateSourcePositionMapper;

import com.google.code.play3.watcher.api.FileWatchCallback;
import com.google.code.play3.watcher.api.FileWatchException;
import com.google.code.play3.watcher.api.FileWatchService;
import com.google.code.play3.watcher.api.FileWatcher;

/**
 * Maven builder used by the plugin in development mode.
 *
 * Executes Maven goal(s) to rebuild the project, watches source files for changes and resolves source positions of
 * compiled classes to their original source files.
 *
 * [1] Source maps are built by scanning project source roots and generated source directories. This replaces the sbt
 * analysis cache based mapping, because the plugin uses the standard Maven compiler plugins for Scala and Java.
 * [2] Template generated sources are mapped back to the Twirl template file by their {@code LINES} metadata.
 * [3] Plugin generated routes sources are mapped back to the routes file by their {@code // @LINE} markers.
 * [4] After the first successful build the existing, not generated source and resource roots are monitored for changes.
 * [5] In multi-module projects only modules containing changed files and their downstream modules are rebuilt.
 * [6] Maven build failures are converted to Play! build failures or build errors for the error page.
 */
public class MavenPlay3Builder
    implements Play3Builder, FileWatchCallback
{
    private static final Pattern PACKAGE_PATTERN = Pattern.compile( "(?m)^\\s*package\\s+([A-Za-z_][A-Za-z0-9_.]*)" );

    private static final Pattern TYPE_PATTERN = Pattern.compile(
        "(?m)^\\s*(?:(?:public|protected|private|abstract|final|static|sealed|non-sealed|strictfp|case|implicit|lazy|override|open|transparent|opaque|inline)\\s+)*(?:class|object|trait|interface|enum|record)\\s+([A-Za-z_$][A-Za-z0-9_$]*)" );

    private List<MavenProject> projects;

    private String sourceEncoding;

    private List<String> goals;

    private List<String> additionalGoals;

    private String assetsPrefix;

    private Log logger;

    private MavenSession session;

    private LifecycleExecutor lifecycleExecutor;

    private PlexusContainer container;

    private String templateCompilationOutputDirectoryName;

    private String routesCompilationOutputDirectoryName;

    private FileWatchService playWatchService;

    private FileWatcher watcher = null; // created after first successful build

    // Forces a reload on the next request (set initially, by forceReload and on compile errors)
    private boolean forceReloadNextTime = true;

    private Map<String, Long> changedFiles = new HashMap<String, Long>();

    private Object changedFilesLock = new Object();

    private boolean afterFirstSuccessfulBuild = false;

    private Map<MavenProject, Map<String, File>> currentSourceMaps;

    private Map<MavenProject, Long> currentClasspathTimestamps;

    private Map<MavenProject, Set<String>> currentClasspathFilePaths;

    /**
     * Creates Maven builder.
     *
     * @param projects projects to build
     * @param sourceEncoding source files encoding
     * @param goals Maven goals to execute during project rebuild
     * @param additionalGoals additional Maven goals to execute during project rebuild
     * @param assetsPrefix web assets URLs prefix
     * @param logger Maven logger
     * @param session Maven session
     * @param lifecycleExecutor Maven lifecycle executor
     * @param container Plexus container
     * @param templateCompilationOutputDirectoryName templates compilation output directory name
     * @param routesCompilationOutputDirectoryName routes compilation output directory name
     * @param playWatchService file watch service
     */
    public MavenPlay3Builder( List<MavenProject> projects, String sourceEncoding, List<String> goals,
                              List<String> additionalGoals, String assetsPrefix, Log logger, MavenSession session,
                              LifecycleExecutor lifecycleExecutor, PlexusContainer container,
                              String templateCompilationOutputDirectoryName,
                              String routesCompilationOutputDirectoryName, FileWatchService playWatchService )
    {
        this.projects = projects;
        this.sourceEncoding = sourceEncoding;
        this.goals = goals;
        this.additionalGoals = additionalGoals;
        this.assetsPrefix = assetsPrefix;
        this.logger = logger;
        this.session = session;
        this.lifecycleExecutor = lifecycleExecutor;
        this.container = container;
        this.templateCompilationOutputDirectoryName = templateCompilationOutputDirectoryName;
        this.routesCompilationOutputDirectoryName = routesCompilationOutputDirectoryName;
        this.playWatchService = playWatchService;

        currentSourceMaps = new HashMap<MavenProject, Map<String, File>>( projects.size() );
        currentClasspathTimestamps = new HashMap<MavenProject, Long>( projects.size() );
        currentClasspathFilePaths = new HashMap<MavenProject, Set<String>>( projects.size() );
        for ( MavenProject p: projects )
        {
            currentClasspathTimestamps.put( p, Long.valueOf( 0 ) );
            currentClasspathFilePaths.put( p, Collections.<String>emptySet() );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override /* FileWatchCallback */
    public void close()
        throws IOException
    {
        if ( watcher != null )
        {
            watcher.close();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override /* FileWatchCallback */
    public void onChange( File changedFile )
    {
        String path = changedFile.getAbsolutePath();
        Long currentTimestamp = Long.valueOf( changedFile.lastModified() );
        synchronized ( changedFilesLock )
        {
            Long prevTimestamp = changedFiles.get( path );
            if ( prevTimestamp == null || !prevTimestamp.equals( currentTimestamp ) )
            {
                logger.debug( "\"" + path + "\" file changed" );
                changedFiles.put( path, currentTimestamp );
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override /* Play3Builder */
    public void forceReload()
    {
        forceReloadNextTime = true;
    }

    /**
     * Resolves the original source file and line for a compiled class.
     *
     * Classes generated from Twirl templates and from routes files are mapped back to their original files using the
     * play3-source-position-mappers module.
     *
     * @param className compiled class name
     * @param line line number in the compiled class source, may be {@code null}
     * @return two-element array with source file and line, or {@code null} when not found
     */
    @Override /* Play3Builder */
    public Object[] findSource( String className, Integer line )
    {
        Object[] result = null;
        String topType = className.split( "\\$" )[0];
        for ( Map<String, File> sourceMap: currentSourceMaps.values() )
        {
            File sourceFile = sourceMap.get( topType );
            if ( sourceFile != null )
            {
                result = new Object[] { sourceFile, line };
                if ( sourceFile.getName().endsWith( ".template.scala" ) )
                {
                    result = mapTemplateSource( sourceFile, line );
                }
                else
                {
                    result = mapRoutesSource( sourceFile, line, result );
                }
                break;
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override /* Play3Builder */
    public boolean build()
        throws Play3BuildFailure, Play3BuildError
    {
        Set<String> changedFilePaths = null;
        Map<String, Long> prevChangedFiles = new HashMap<String, Long>();
        synchronized ( changedFilesLock )
        {
            if ( !changedFiles.isEmpty() )
            {
                changedFilePaths = changedFiles.keySet();
                prevChangedFiles = changedFiles;
                changedFiles = new HashMap<String, Long>();
            }
        }

        if ( !forceReloadNextTime && changedFilePaths == null )
        {
            return false;
        }

        List<MavenProject> projectsToBuild = projects;
        // See note [5] in the class docstring
        if ( afterFirstSuccessfulBuild && !forceReloadNextTime && projects.size() > 1 )
        {
            projectsToBuild = calculateProjectsToBuild( changedFilePaths );
        }

        MavenExecutionResult result = executeBuild( projectsToBuild, goals );

        boolean shouldReload = forceReloadNextTime;
        forceReloadNextTime = result.hasExceptions();

        if ( !result.hasExceptions() && !additionalGoals.isEmpty() )
        {
            List<MavenProject> onlyMe = Arrays.asList( new MavenProject[] { session.getCurrentProject() } );

            result = executeBuild( onlyMe, additionalGoals );

            forceReloadNextTime = result.hasExceptions();
        }

        if ( result.hasExceptions() )
        {
            // See note [6] in the class docstring
            synchronized ( changedFilesLock )
            {
                changedFiles.putAll( prevChangedFiles ); // restore previously changed paths, required for next rebuild
            }
            Throwable firstException = result.getExceptions().get( 0 ); // LifecycleExecutionException
            Throwable t = firstException.getCause();
            if ( t instanceof MojoFailureException || t instanceof MojoExecutionException )
            {
                Throwable cause = t.getCause();
                if ( cause instanceof Play3BuildException )
                {
                    throw new Play3BuildFailure( (Play3BuildException) cause, sourceEncoding );
                }
                throw new Play3BuildError( t.getClass().getSimpleName() + ": " + t.getMessage(), t );
            }
            if ( t instanceof PluginExecutionException )
            {
                Throwable cause = t.getCause();
                throw new Play3BuildError( cause.getClass().getSimpleName() + ": " + cause.getMessage(), cause );
            }
            throw new Play3BuildError( t.getClass().getSimpleName() + ": " + t.getMessage(), t );
        }

        // no exceptions
        if ( !afterFirstSuccessfulBuild ) // this was first successful build
        {
            afterFirstSuccessfulBuild = true;

            if ( playWatchService != null )
            {
                // See note [4] in the class docstring
                List<File> monitoredDirectories = new ArrayList<File>();
                for ( MavenProject p: projects )
                {
                    String targetDirectory = p.getBuild().getDirectory();
                    for ( String sourceRoot: p.getCompileSourceRoots() )
                    {
                        if ( !sourceRoot.startsWith( targetDirectory ) && new File( sourceRoot ).isDirectory() )
                        {
                            monitoredDirectories.add( new File( sourceRoot ) );
                        }
                    }
                    for ( Resource resource: p.getResources() )
                    {
                        String resourceRoot = resource.getDirectory();
                        if ( !resourceRoot.startsWith( targetDirectory ) && new File( resourceRoot ).isDirectory() )
                        {
                            monitoredDirectories.add( new File( resourceRoot ) );
                        }
                    }
                }

                try
                {
                    watcher = playWatchService.watch( monitoredDirectories, this );
                }
                catch ( FileWatchException e )
                {
                    logger.warn( "File watcher initialization failed. Running without hot-reload functionality.", e );
                }
            }
        }

        // See note [1] in the class docstring
        Map<MavenProject, Map<String, File>> sourceMaps = new HashMap<MavenProject, Map<String, File>>( currentSourceMaps );
        for ( MavenProject p: projectsToBuild )
        {
            sourceMaps.put( p, buildSourceMap( p ) );
        }
        this.currentSourceMaps = sourceMaps;

        for ( MavenProject p: projectsToBuild )
        {
            long lastModifiedTime = 0L;
            Set<String> outputFilePaths = new HashSet<String>();
            File outputDirectory = new File( p.getBuild().getOutputDirectory() );
            if ( outputDirectory.exists() && outputDirectory.isDirectory() )
            {
                DirectoryScanner classPathScanner = new DirectoryScanner();
                classPathScanner.setBasedir( outputDirectory );
                classPathScanner.setExcludes( new String[] { assetsPrefix + "**" } );
                classPathScanner.scan();
                String[] files = classPathScanner.getIncludedFiles();
                for ( String fileName: files )
                {
                    File f = new File( outputDirectory, fileName );
                    outputFilePaths.add( f.getAbsolutePath() );
                    long lmf = f.lastModified();
                    if ( lmf > lastModifiedTime )
                    {
                        lastModifiedTime = lmf;
                    }
                }
            }
            if ( !shouldReload
                && ( lastModifiedTime > currentClasspathTimestamps.get( p ).longValue() || !outputFilePaths.equals( currentClasspathFilePaths.get( p ) ) ) )
            {
                shouldReload = true;
            }
            currentClasspathTimestamps.put( p, Long.valueOf( lastModifiedTime ) );
            currentClasspathFilePaths.put( p, outputFilePaths );
        }

        return shouldReload;
    }

    private MavenExecutionResult executeBuild( List<MavenProject> projectsToBuild, List<String> goalsToExecute )
    {
        MavenExecutionRequest request = DefaultMavenExecutionRequest.copy( session.getRequest() );
        request.setStartTime( new Date() );
        request.setExecutionListener( new ExecutionEventLogger() );
        request.setGoals( goalsToExecute );

        MavenExecutionResult result = new DefaultMavenExecutionResult();

        final MavenSession newSession = new MavenSession( container, session.getRepositorySession(), request, result );
        newSession.setProjects( projectsToBuild );
        newSession.setCurrentProject( session.getCurrentProject() );
        newSession.setParallel( session.isParallel() );
        newSession.setProjectDependencyGraph( session.getProjectDependencyGraph() );

        Thread mavenBuildThread = new Thread( new MavenPlay3BuilderRunnable( lifecycleExecutor, newSession ) );
        mavenBuildThread.start();
        try
        {
            mavenBuildThread.join();
        }
        catch ( InterruptedException e )
        {
            throw new RuntimeException( e );
        }

        return result;
    }

    private Map<String, File> buildSourceMap( MavenProject p )
    {
        Map<String, File> sourceMap = new HashMap<String, File>();
        Set<String> sourceRoots = new LinkedHashSet<String>();
        for ( String sourceRoot: p.getCompileSourceRoots() )
        {
            sourceRoots.add( sourceRoot );
        }
        File targetDirectory = new File( p.getBuild().getDirectory() );
        sourceRoots.add( new File( targetDirectory, routesCompilationOutputDirectoryName + "/main" ).getAbsolutePath() );
        sourceRoots
            .add( new File( targetDirectory, templateCompilationOutputDirectoryName + "/main" ).getAbsolutePath() );

        for ( String sourceRoot: sourceRoots )
        {
            File sourceRootDirectory = new File( sourceRoot );
            if ( sourceRootDirectory.isDirectory() )
            {
                for ( File sourceFile: findSourceFiles( sourceRootDirectory ) )
                {
                    scanSourceFile( sourceFile, sourceMap );
                }
            }
        }
        return sourceMap;
    }

    private List<File> findSourceFiles( File sourceRootDirectory )
    {
        DirectoryScanner scanner = new DirectoryScanner();
        scanner.setBasedir( sourceRootDirectory );
        scanner.setIncludes( new String[] { "**/*.java", "**/*.scala" } );
        scanner.addDefaultExcludes();
        scanner.scan();
        String[] fileNames = scanner.getIncludedFiles();
        List<File> result = new ArrayList<File>( fileNames.length );
        for ( String fileName: fileNames )
        {
            result.add( new File( sourceRootDirectory, fileName ) );
        }
        return result;
    }

    private void scanSourceFile( File sourceFile, Map<String, File> sourceMap )
    {
        String content;
        try
        {
            content = readFileAsString( sourceFile );
        }
        catch ( IOException e )
        {
            return;
        }

        String packageName = null;
        Matcher packageMatcher = PACKAGE_PATTERN.matcher( content );
        if ( packageMatcher.find() )
        {
            packageName = packageMatcher.group( 1 );
        }

        boolean foundType = false;
        Matcher typeMatcher = TYPE_PATTERN.matcher( content );
        while ( typeMatcher.find() )
        {
            foundType = true;
            String typeName = typeMatcher.group( 1 );
            String className = packageName != null ? packageName + '.' + typeName : typeName;
            sourceMap.put( className, sourceFile );
        }

        if ( !foundType )
        {
            // fall back to the file name convention
            String fileName = sourceFile.getName();
            String typeName = null;
            if ( fileName.endsWith( ".template.scala" ) )
            {
                typeName = fileName.substring( 0, fileName.length() - ".template.scala".length() );
            }
            else if ( fileName.endsWith( ".java" ) )
            {
                typeName = fileName.substring( 0, fileName.length() - ".java".length() );
            }
            else if ( fileName.endsWith( ".scala" ) )
            {
                typeName = fileName.substring( 0, fileName.length() - ".scala".length() );
            }
            if ( typeName != null )
            {
                String className = packageName != null ? packageName + '.' + typeName : typeName;
                sourceMap.put( className, sourceFile );
            }
        }
    }

    private String readFileAsString( File file )
        throws IOException
    {
        Charset charset = sourceEncoding != null ? Charset.forName( sourceEncoding ) : Charset.defaultCharset();
        return new String( Files.readAllBytes( file.toPath() ), charset );
    }

    private Object[] mapTemplateSource( File sourceFile, Integer line )
    {
        Object[] result = null;
        try
        {
            // See note [2] in the class docstring
            Play3TemplateSourcePositionMapper mapper = new Play3TemplateSourcePositionMapper();
            mapper.setCharsetName( sourceEncoding );
            Play3TemplateGeneratedSource template = mapper.getGeneratedSource( sourceFile );
            if ( template != null && template.getSourceFileName() != null )
            {
                File originalSourceFile = resolveSourceFile( template.getSourceFileName() );
                Integer originalLine = null;
                if ( line != null )
                {
                    int mappedLine = template.mapLine( line.intValue() );
                    if ( mappedLine > 0 )
                    {
                        originalLine = Integer.valueOf( mappedLine );
                    }
                }
                result = new Object[] { originalSourceFile, originalLine };
            }
        }
        catch ( IOException e )
        {
            // ignore
        }
        catch ( RuntimeException e )
        {
            // ignore
        }
        return result;
    }

    private Object[] mapRoutesSource( File sourceFile, Integer line, Object[] defaultValue )
    {
        Object[] result = defaultValue;
        try
        {
            // See note [3] in the class docstring
            Play3RoutesSourcePositionMapper mapper = new Play3RoutesSourcePositionMapper();
            mapper.setCharsetName( sourceEncoding );
            Play3RoutesGeneratedSource routes = mapper.getGeneratedSource( sourceFile );
            if ( routes != null && routes.getSourceFileName() != null )
            {
                File originalSourceFile = resolveSourceFile( routes.getSourceFileName() );
                Integer originalLine = null;
                if ( line != null )
                {
                    int mappedLine = routes.mapLine( line.intValue() );
                    if ( mappedLine > 0 )
                    {
                        originalLine = Integer.valueOf( mappedLine );
                    }
                }
                result = new Object[] { originalSourceFile, originalLine };
            }
        }
        catch ( IOException e )
        {
            // ignore
        }
        catch ( RuntimeException e )
        {
            // ignore
        }
        return result;
    }

    private File resolveSourceFile( String sourceFileName )
    {
        File result = new File( sourceFileName );
        if ( !result.isAbsolute() && !result.exists() )
        {
            for ( MavenProject p: projects )
            {
                File candidate = new File( p.getBasedir(), sourceFileName );
                if ( candidate.exists() )
                {
                    result = candidate;
                    break;
                }
            }
        }
        return result;
    }

    private List<MavenProject> calculateProjectsToBuild( Set<String> changedFilePaths )
    {
        Set<MavenProject> changedProjects = new HashSet<MavenProject>( projects.size() );
        for ( String path: changedFilePaths )
        {
            MavenProject p = findProjectFor( path );
            if ( p != null )
            {
                changedProjects.add( p );
            }
        }

        Set<MavenProject> changedAndDependentProjects = new HashSet<MavenProject>( projects.size() );
        for ( MavenProject p: changedProjects )
        {
            changedAndDependentProjects.add( p );
            List<MavenProject> deps = session.getProjectDependencyGraph().getDownstreamProjects( p, true/* transitive */ );
            for ( MavenProject depP: deps )
            {
                if ( projects.contains( depP ) )
                {
                    changedAndDependentProjects.addAll( deps );
                }
            }
        }

        List<MavenProject> result = new ArrayList<MavenProject>( changedAndDependentProjects.size() );
        for ( MavenProject p: projects )
        {
            if ( changedAndDependentProjects.contains( p ) )
            {
                result.add( p );
            }
        }
        return result;
    }

    private MavenProject findProjectFor( String filePath )
    {
        MavenProject result = null;
        search:
        for ( MavenProject p: projects )
        {
            for ( String sourceRoot: p.getCompileSourceRoots() )
            {
                if ( filePath.startsWith( sourceRoot ) )
                {
                    result = p;
                    break search;
                }
            }
            for ( Resource resource: p.getResources() )
            {
                if ( filePath.startsWith( resource.getDirectory() ) )
                {
                    result = p;
                    break search;
                }
            }
        }
        return result;
    }

}
