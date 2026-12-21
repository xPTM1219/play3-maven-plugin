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
import java.net.URLConnection;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;

import org.apache.tools.ant.BuildException;
import org.apache.tools.ant.taskdefs.Java;

import com.google.code.play3.provider.api.Play3Provider;
import com.google.code.play3.provider.api.Play3Runner;

/**
 * Base class for Play&#33; server asynchronously starting ("start" and "start-server") mojos.
 * 
 * @author <a href="mailto:gslowikowski@gmail.com">Grzegorz Slowikowski</a>
 */
public abstract class AbstractPlay3StartServerMojo
    extends AbstractPlay3ServerMojo
{
    /**
     * Creates the Ant Java task that starts the Play! server.
     *
     * @param spawn whether the JVM is spawned asynchronously
     * @return prepared Ant Java task
     * @throws MojoExecutionException when the server is already running or the task cannot be prepared
     */
    protected Java getStartServerTask( boolean spawn )
        throws MojoExecutionException
    {
        File baseDir = project.getBasedir();

        File pidFile = new File( baseDir, "RUNNING_PID" );
        if ( pidFile.exists() )
        {
            throw new MojoExecutionException( String.format( "Play! Server already started (\"%s\" file found)",
                                                             pidFile.getName() ) );
        }

        Play3Provider play3Provider = getProvider();
        Play3Runner play3Runner = play3Provider.getRunner();

        Java javaTask = prepareAntJavaTask( play3Runner.getServerMainClass() );
        if ( spawn )
        {
            javaTask.setSpawn( true );
        }
        else
        {
            javaTask.setFailonerror( true );
            PidFileDeleter.getInstance().add( pidFile );
        }

        // moving here wasn't good PidFileDeleter.getInstance().add( pidFile );
        // addSystemProperty( javaTask, "pidFile", pidFile.getAbsolutePath() );

        /*if ( logFile != null )
        {
            if ( spawn )
            {
                addSystemProperty( javaTask, "outFile", logFile.getAbsolutePath() );
            }
            else
            {
                javaTask.setOutput( logFile );
            }
        }*/

        return javaTask;
    }

    /**
     * Converts a relative check URL to an absolute URL.
     *
     * @param url relative or absolute URL
     * @return absolute URL
     */
    protected String getRootUrl( String url )
    {
        String result = url; // maybe is already absolute
        if ( !url.startsWith( "http:" ) && !url.startsWith( "https:" ) )
        {
            result = String.format( "http://0.0.0.0:9000%s", url ); // was relative, make absolute one
        }
        return result;
    }

    // startTimeout in milliseconds
    /**
     * Waits until the server answers at the given URL.
     *
     * @param rootUrl absolute check URL
     * @param runner server runner
     * @param startTimeout start timeout in milliseconds
     * @param spawned whether the server was spawned asynchronously
     * @throws MojoExecutionException when the server fails to start within the timeout
     * @throws IOException when the check cannot be performed
     */
    protected void waitForServerStarted( String rootUrl, JavaRunnable runner, int startTimeout, boolean spawned )
        throws MojoExecutionException, IOException
    {
        long endTimeMillis = startTimeout > 0 ? System.currentTimeMillis() + startTimeout : 0L;
        boolean started = false;

        URL connectUrl = new URL( rootUrl );
        int verifyWaitDelay = 1000;
        while ( !started )
        {
            if ( startTimeout > 0 && endTimeMillis - System.currentTimeMillis() < 0L )
            {
                if ( spawned )
                {
                    InternalPlay3StopMojo internalStop = new InternalPlay3StopMojo();
                    internalStop.project = project;
                    try
                    {
                        internalStop.execute();
                    }
                    catch ( MojoExecutionException e )
                    {
                        // just ignore
                    }
                    catch ( MojoFailureException e )
                    {
                        // just ignore
                    }
                }
                throw new MojoExecutionException( String.format( "Failed to start Play! server in %d ms",
                                                                 Integer.valueOf( startTimeout ) ) );
            }

            BuildException runnerException = runner.getException();
            if ( runnerException != null )
            {
                throw new MojoExecutionException( "Play! server start exception", runnerException );
            }

            try
            {
                URLConnection conn = connectUrl.openConnection();
                if ( startTimeout > 0 )
                {
                    int connectTimeOut =
                        Long.valueOf( Math.min( endTimeMillis - System.currentTimeMillis(),
                                                Integer.valueOf( Integer.MAX_VALUE ).longValue() ) ).intValue();
                    if ( connectTimeOut > 0 )
                    {
                        conn.setConnectTimeout( connectTimeOut );
                    }
                }
                connectUrl.openConnection().getContent();
                started = true;
            }
            catch ( Exception e )
            {
                // return false;
            }

            if ( !started )
            {
                long sleepTime = verifyWaitDelay;
                if ( startTimeout > 0 )
                {
                    sleepTime = Math.min( sleepTime, endTimeMillis - System.currentTimeMillis() );
                }
                if ( sleepTime > 0 )
                {
                    try
                    {
                        Thread.sleep( sleepTime );
                    }
                    catch ( InterruptedException e )
                    {
                        throw new MojoExecutionException( "?", e );
                    }
                }
            }
        }
    }

    private static class InternalPlay3StopMojo
        extends AbstractPlay3StopServerMojo
    {
        @Override
        protected void internalExecute()
            throws MojoExecutionException, MojoFailureException, IOException
        {
            stopServer();
        }
    }

}
