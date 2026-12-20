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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.repository.ArtifactRepository;
import org.apache.maven.artifact.resolver.ArtifactResolutionException;
import org.apache.maven.artifact.resolver.ArtifactResolutionRequest;
import org.apache.maven.artifact.resolver.ArtifactResolutionResult;
import org.apache.maven.artifact.resolver.ResolutionErrorHandler;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.apache.maven.repository.RepositorySystem;

import org.codehaus.plexus.util.FileUtils;

import com.google.code.play3.provider.api.Play3Provider;
import com.google.code.play3.provider.api.Play3Providers;

/**
 * Abstract base class for Play&#33; Mojos.
 * 
 * @author <a href="mailto:gslowikowski@gmail.com">Grzegorz Slowikowski</a>
 */
public abstract class AbstractPlay3Mojo
    extends AbstractMojo
{
    /**
     * Used to automatically select one of the "well known" Play&#33; providers if no provider added explicitly as plugin's dependency.
     * 
     * @since 1.0.0
     */
    @Parameter( property = "play3.version" )
    protected String playVersion;

    /**
     * <i>Maven Internal</i>: Project to interact with.
     */
    @Parameter( defaultValue = "${project}", readonly = true, required = true )
    protected MavenProject project; // == session.getCurrentProject()

    /**
     * The current build session instance.
     */
    @Parameter( defaultValue = "${session}", readonly = true, required = true )
    protected MavenSession session;

    /**
     * Location of the local repository.
     */
    @Parameter( property = "localRepository", readonly = true, required = true )
    protected ArtifactRepository localRepo;

    /**
     * Remote repositories used by the resolver
     */
    @Parameter( property = "project.remoteArtifactRepositories", readonly = true, required = true )
    protected List<ArtifactRepository> remoteRepos;

    /**
     * ...
     */
    @Component
    protected RepositorySystem repositorySystem;

    /**
     * ...
     */
    @Component
    protected ResolutionErrorHandler resolutionErrorHandler;

    /**
     * Plugin's groupId used for well known providers resolution
     */
    @Parameter( property = "plugin.groupId", readonly = true, required = true )
    protected String pluginGroupId;

    /**
     * Plugin's version used for well known providers resolution
     */
    @Parameter( property = "plugin.version", readonly = true, required = true )
    protected String pluginVersion;

    /**
     * Map of provider implementations. For now only zero or one allowed.
     */
    @Component( role = Play3Provider.class )
    private Map<String, Play3Provider> play3Providers;

    /**
     * {@inheritDoc}
     */
    @Override
    public void execute()
        throws MojoExecutionException, MojoFailureException
    {
        if ( !"pom".equals( project.getPackaging() ) )
        {
            try
            {
                long ts = System.currentTimeMillis();
                internalExecute();
                long te = System.currentTimeMillis();
                getLog().debug( String.format( "Mojo execution time: %d ms", Long.valueOf( te - ts ) ) );
            }
            catch ( IOException e )
            {
                throw new MojoExecutionException( "?", e );
            }
        }
    }

    /**
     * Runs the mojo logic.
     *
     * @throws MojoExecutionException when the plugin execution fails
     * @throws MojoFailureException when the build fails
     * @throws IOException when a file operation fails
     */
    protected abstract void internalExecute()
        throws MojoExecutionException, MojoFailureException, IOException;

    /**
     * Opens a buffered reader for a file.
     *
     * @param file file to read
     * @param encoding file encoding, or {@code null} for the platform default
     * @return buffered reader
     * @throws FileNotFoundException when the file does not exist
     * @throws UnsupportedEncodingException when the encoding is not supported
     */
    protected final BufferedReader createBufferedFileReader( File file, String encoding )
        throws FileNotFoundException, UnsupportedEncodingException
    {
        FileInputStream fis = new FileInputStream( file );
        InputStreamReader isr = encoding != null ? new InputStreamReader( fis, encoding ) : new InputStreamReader( fis );
        return new BufferedReader( isr );
    }

    /**
     * Opens a buffered writer for a file.
     *
     * @param file file to write
     * @param encoding file encoding, or {@code null} for the platform default
     * @return buffered writer
     * @throws FileNotFoundException when the file cannot be opened
     * @throws UnsupportedEncodingException when the encoding is not supported
     */
    protected final BufferedWriter createBufferedFileWriter( File file, String encoding )
        throws FileNotFoundException, UnsupportedEncodingException
    {
        FileOutputStream fos = new FileOutputStream( file );
        OutputStreamWriter osw = encoding != null ? new OutputStreamWriter( fos, encoding ) : new OutputStreamWriter( fos );
        return new BufferedWriter( osw );
    }

    /**
     * Reads the first line of a file.
     *
     * @param file file to read
     * @param encoding file encoding, or {@code null} for the platform default
     * @return first line, or {@code null} when the file is empty
     * @throws IOException when the file cannot be read
     */
    protected String readFileFirstLine( File file, String encoding )
        throws IOException
    {
        String result = null;

        BufferedReader is = createBufferedFileReader( file, encoding );
        try
        {
            result = is.readLine();
        }
        finally
        {
            is.close();
        }
        return result;
    }

    /**
     * Writes a string to a file.
     *
     * @param file file to write
     * @param encoding file encoding, or {@code null} for the platform default
     * @param line content to write
     * @throws IOException when the file cannot be written
     */
    protected void writeToFile( File file, String encoding, String line )
        throws IOException
    {
        BufferedWriter writer = createBufferedFileWriter( file, encoding );
        try
        {
            writer.write( line );
        }
        finally
        {
            writer.flush();
            writer.close();
        }
    }

    /**
     * Creates a directory.
     *
     * @param directory directory to create
     * @param overwrite remove existing directory contents when {@code true}
     * @throws IOException when the directory cannot be created or cleaned
     */
    protected void createDirectory( File directory, boolean overwrite )
        throws IOException
    {
        if ( directory.exists() )
        {
            if ( directory.isDirectory() )
            {
                if ( overwrite )
                {
                    FileUtils.cleanDirectory( directory );
                }
            }
            else
            // file if ( directory.isFile() )
            {
                getLog().info( String.format( "Deleting \"%s\" file", directory ) ); // TODO-more descriptive message
                if ( !directory.delete() )
                {
                    throw new IOException( String.format( "Cannot delete \"%s\" file", directory.getCanonicalPath() ) );
                }
            }
        }

        if ( !directory.exists() )
        {
            if ( !directory.mkdirs() )
            {
                throw new IOException( String.format( "Cannot create \"%s\" directory", directory.getCanonicalPath() ) );
            }
        }
    }

    // Cached classloaders
    private static final ConcurrentHashMap<String, ClassLoader> CACHED_CLASS_LOADERS =
        new ConcurrentHashMap<String, ClassLoader>( 2 );

    private static ClassLoader getCachedClassLoader( String providerId )
    {
        return CACHED_CLASS_LOADERS.get( providerId );
    }

    private static void setCachedClassLoader( String providerId, ClassLoader classLoader )
    {
        CACHED_CLASS_LOADERS.put( providerId, classLoader );
    }

    /**
     * Returns the Play! provider. It selects a declared provider, or autodetects one.
     *
     * @return Play! provider
     * @throws MojoExecutionException when provider selection fails
     */
    protected Play3Provider getProvider()
        throws MojoExecutionException
    {
        Play3Provider provider = null;
        if ( !play3Providers.isEmpty() )
        {
            provider = getDeclaredProvider();
        }
        else
        {
            provider = getWellKnownProvider();
        }
        return provider;
    }

    private Play3Provider getDeclaredProvider()
        throws MojoExecutionException
    {
        if ( play3Providers.size() > 1 )
        {
            throw new MojoExecutionException( "Too many Play! providers defined. A maximum of one allowed." );
        }

        Map.Entry<String, Play3Provider> providerEntry = play3Providers.entrySet().iterator().next();
        String providerId = providerEntry.getKey();
        Play3Provider provider = providerEntry.getValue();

        getLog().debug( String.format( "Using declared provider \"%s\".", providerId ) );

        return provider;
    }

    private Play3Provider getWellKnownProvider()
        throws MojoExecutionException
    {
        try
        {
            String providerId = Play3Providers.getDefaultProviderId( playVersion );
            ClassLoader providerClassLoader = getCachedClassLoader( providerId );
            if ( providerClassLoader == null )
            {
                getLog().debug( String.format( "Cached classloader for provider \"%s\" not available.", providerId ) );
            }
            else
            {
                if ( providerClassLoader.getParent() == Thread.currentThread().getContextClassLoader() )
                {
                    getLog().debug( String.format( "Using cached classloader for provider \"%s\".", providerId ) );
                }
                else
                {
                    getLog().debug( String.format( "Invalidated cached classloader for provider \"%s\". Parent classloader changed from %d to %d.",
                                                   providerId,
                                                   Integer.valueOf( providerClassLoader.getParent().hashCode() ),
                                                   Integer.valueOf( Thread.currentThread().getContextClassLoader().hashCode() ) ) );
                    providerClassLoader = null;
                }
            }

            if ( providerClassLoader == null )
            {
                Set<Artifact> providerArtifacts =
                    getResolvedArtifact( pluginGroupId, "play3-provider-" + providerId, pluginVersion );
                List<File> classPathFiles = new ArrayList<File>( providerArtifacts.size()/*providerDependencies.size() + 2*/ );
                for ( Artifact dependencyArtifact : providerArtifacts/*providerDependencies*/ )
                {
                    classPathFiles.add( dependencyArtifact.getFile() );
                }

                List<URL> classPathUrls = new ArrayList<URL>( classPathFiles.size() );
                for ( File classPathFile : classPathFiles )
                {
                    classPathUrls.add( new URL( classPathFile.toURI().toASCIIString() ) );
                }

                providerClassLoader =
                    new URLClassLoader( classPathUrls.toArray( new URL[classPathUrls.size()] ),
                                        Thread.currentThread().getContextClassLoader() );
                getLog().debug( String.format( "Setting cached classloader for provider \"%s\" with parent classloader %d",
                                               providerId, Integer.valueOf( providerClassLoader.getParent().hashCode() ) ) );
                setCachedClassLoader( providerId, providerClassLoader );
            }

            ServiceLoader<Play3Provider> providerServiceLoader =
                ServiceLoader.load( Play3Provider.class, providerClassLoader );
            // get first (there should be exactly one)
            Play3Provider provider = providerServiceLoader.iterator().next();

            getLog().debug( String.format( "Using autodetected provider \"%s\".", providerId ) );

            return provider;
        }
        catch ( ArtifactResolutionException e )
        {
            throw new MojoExecutionException( "Provider autodetection failed", e );
        }
        catch ( MalformedURLException e )
        {
            throw new MojoExecutionException( "Provider autodetection failed", e );
        }
    }

    // Private utility methods

    protected/*private*/ Set<Artifact> getResolvedArtifact( String groupId, String artifactId, String version )
        throws ArtifactResolutionException
    {
        return getResolvedArtifact( groupId, artifactId, version, true );
    }

    protected/*private*/ Set<Artifact> getResolvedArtifact( String groupId, String artifactId, String version,
                                                             boolean transitively )
        throws ArtifactResolutionException
    {
        Artifact artifact =
            repositorySystem.createArtifact( groupId, artifactId, version, Artifact.SCOPE_RUNTIME, "jar" );
        return getResolvedArtifact( artifact, transitively );
    }

    protected/*private*/ Set<Artifact> getResolvedArtifact( Artifact artifact, boolean transitively )
        throws ArtifactResolutionException
    {
        ArtifactResolutionRequest request =
            new ArtifactResolutionRequest().setArtifact( artifact ).setLocalRepository( localRepo ).setRemoteRepositories( remoteRepos ).setResolveTransitively( transitively );
        ArtifactResolutionResult result = repositorySystem.resolve( request );
        resolutionErrorHandler.throwErrors( request, result );
        return result.getArtifacts();
    }

    /**
     * Checks whether a project matches an artifact selector.
     *
     * @param p project to check
     * @param selector artifactId, {@code :artifactId}, or {@code groupId:artifactId}
     * @return {@code true} when the project matches
     */
    protected boolean isMatchingProject( MavenProject p, String selector )
    {
        boolean result;
        if ( !selector.contains( ":" ) ) // artifactId
        {
            result = selector.equals( p.getArtifactId() );
        }
        else if ( selector.startsWith( ":" ) ) // :artifactId
        {
            result = selector.equals( ":" + p.getArtifactId() );
        }
        else // groupId:artifactId
        {
            result = selector.equals( p.getGroupId() + ":" + p.getArtifactId() );
        }
        return result;
    }

}
