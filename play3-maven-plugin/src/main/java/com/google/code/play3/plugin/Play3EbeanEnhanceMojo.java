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
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;

import com.google.code.play3.provider.api.Play3EbeanEnhancer;
import com.google.code.play3.provider.api.Play3Provider;

/**
 * Enhance Ebean entity classes.
 *
 * @author <a href="mailto:gslowikowski@gmail.com">Grzegorz Slowikowski</a>
 * @since 1.0.0
 */
@Mojo( name = "ebean-enhance", defaultPhase = LifecyclePhase.PROCESS_CLASSES, requiresDependencyResolution = ResolutionScope.COMPILE )
public class Play3EbeanEnhanceMojo
    extends AbstractPlay3EnhanceMojo
{
    /**
     * Comma-separated list of packages with Ebean models to enhance.
     *
     * @since 1.0.0
     */
    @Parameter( property = "play3.ebeanModels" )
    private String ebeanModels;

    /**
     * Project classpath.
     */
    @Parameter( property = "project.compileClasspathElements", readonly = true, required = true )
    private List<String> classpathElements;

    /**
     * {@inheritDoc}
     */
    @Override
    protected void internalExecute()
        throws MojoExecutionException, MojoFailureException, IOException
    {
        File outputDirectory = new File( project.getBuild().getOutputDirectory() );

        File timestampFile = getTimestampFile( "play_ebean_instrumentation" );
        long lastEnhanced = 0L;
        if ( timestampFile.exists() )
        {
            String line = readFileFirstLine( timestampFile, "ASCII" );
            try
            {
                lastEnhanced = Long.parseLong( line );
            }
            catch ( NumberFormatException e )
            {
                getLog().warn( String.format( "Invalid Ebean enhancement timestamp in \"%s\" file",
                                              timestampFile.getPath() ) );
            }
        }

        int processedFiles = 0;
        int enhancedFiles = 0;

        List<String> classpathElementsCopy = new ArrayList<String>( classpathElements );
        classpathElementsCopy.remove( outputDirectory.getAbsolutePath() );
        List<File> classpathFiles = new ArrayList<File>( classpathElementsCopy.size() );
        for ( String path : classpathElementsCopy )
        {
            classpathFiles.add( new File( path ) );
        }

        List<URL> classPathUrls = new ArrayList<URL>( classpathFiles.size() + 1 );
        for ( File classpathFile : classpathFiles )
        {
            classPathUrls.add( classpathFile.toURI().toURL() );
        }
        classPathUrls.add( outputDirectory.toURI().toURL() );

        Play3Provider play3Provider = getProvider();
        Play3EbeanEnhancer enhancer = play3Provider.getEbeanEnhancer();
        if ( enhancer == null )
        {
            throw new MojoExecutionException( "Ebean enhancement is not supported by the selected provider" );
        }
        enhancer.setOutputDirectory( outputDirectory );
        enhancer.setClassPathUrls( classPathUrls );
        String models = this.ebeanModels;
        if ( models == null || "".equals( models ) )
        {
            models = enhancer.getModelsToEnhance();
        }

        List<File> modelClassesToEnhance = collectClassFilesToEnhance( lastEnhanced, outputDirectory, models );
        for ( File classFile : modelClassesToEnhance )
        {
            processedFiles++;
            try
            {
                if ( enhancer.enhanceModel( classFile ) )
                {
                    enhancedFiles++;
                    getLog().debug( String.format( "\"%s\" enhanced", classFile.getPath() ) );
                }
                else
                {
                    getLog().debug( String.format( "\"%s\" skipped", classFile.getPath() ) );
                }
            }
            catch ( Exception e )
            {
                throw new MojoExecutionException( String.format( "Ebean enhancement of \"%s\" failed",
                                                                 classFile.getPath() ), e );
            }
        }

        if ( enhancedFiles > 0 )
        {
            writeToFile( timestampFile, "ASCII", Long.toString( System.currentTimeMillis() ) );
        }

        if ( processedFiles > 0 )
        {
            getLog().info( String.format( "%d Ebean %s processed, %d enhanced", Integer.valueOf( processedFiles ),
                                          processedFiles > 1 ? "classes" : "class", Integer.valueOf( enhancedFiles ) ) );
        }
        else
        {
            getLog().info( "No Ebean classes to enhance" );
        }
    }

    /**
     * Collects class files to enhance from a comma-separated list of packages.
     *
     * @param lastEnhanced previous enhancement timestamp
     * @param outputDirectory directory containing classes to enhance
     * @param packageNames package names include filter
     * @return list of files to enhance
     */
    public List<File> collectClassFilesToEnhance( long lastEnhanced, File outputDirectory, String packageNames )
    {
        if ( packageNames == null || packageNames.isEmpty() )
        {
            return collectClassFilesToEnhanceFromPackage( lastEnhanced, outputDirectory, "", true );
        }

        List<File> result = new ArrayList<File>();

        String[] pkgs = packageNames.split( "," );
        for ( int i = 0; i < pkgs.length; i++ )
        {
            String pkg = pkgs[i].trim().replace( '.', '/' );

            boolean recurse = false;
            if ( pkg.endsWith( "**" ) )
            {
                recurse = true;
                pkg = pkg.substring( 0, pkg.length() - 2 );
            }
            else if ( pkg.endsWith( "*" ) )
            {
                recurse = true;
                pkg = pkg.substring( 0, pkg.length() - 1 );
            }

            pkg = trimSlash( pkg );

            result.addAll( collectClassFilesToEnhanceFromPackage( lastEnhanced, outputDirectory, pkg, recurse ) );
        }
        return result;
    }

    private List<File> collectClassFilesToEnhanceFromPackage( long lastEnhanced, File outputDirectory, String dir,
                                                              boolean recurse )
    {
        List<File> result = new ArrayList<File>();

        File d = new File( outputDirectory.getAbsolutePath(), dir );
        if ( !d.exists() )
        {
            getLog().warn( String.format( "\"%s\" directory does not exist", d.getPath() ) );
        }
        else if ( !d.isDirectory() )
        {
            getLog().warn( String.format( "\"%s\" is not a directory", d.getPath() ) );
        }
        else
        {
            for ( File file : d.listFiles() )
            {
                if ( file.isDirectory() )
                {
                    if ( recurse )
                    {
                        String subdir = dir + "/" + file.getName();
                        result.addAll( collectClassFilesToEnhanceFromPackage( lastEnhanced, outputDirectory, subdir,
                                                                              recurse ) );
                    }
                }
                else
                {
                    if ( file.getName().endsWith( ".class" ) && ( file.lastModified() > lastEnhanced ) )
                    {
                        result.add( file );
                    }
                }
            }
        }
        return result;
    }

    private String trimSlash( String dir )
    {
        String result = dir;
        if ( dir.endsWith( "/" ) )
        {
            result = dir.substring( 0, dir.length() - 1 );
        }
        return result;
    }

}
