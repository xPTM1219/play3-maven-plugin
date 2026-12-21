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

package com.google.code.play3.provider.play30.run;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import java.util.Map;

import play.core.BuildLink;

import com.google.code.play3.provider.api.Play3Builder;
import com.google.code.play3.provider.api.Play3BuildError;
import com.google.code.play3.provider.api.Play3BuildFailure;

/**
 * Reloader implementing Play! {@link BuildLink}. It delegates project rebuilds to the Maven builder and creates a new
 * application class loader when a reload is required.
 */
public class Reloader
    implements BuildLink
{
    private Play3Builder buildLink;

    private ClassLoader baseLoader;

    private File projectPath;

    private List<File> outputDirectories;

    private Map<String, String> devSettings;

    private volatile URLClassLoader currentApplicationClassLoader = null;

    private int classLoaderVersion = 0;

    /**
     * Creates reloader.
     * 
     * @param buildLink Maven builder.
     * @param baseLoader base class loader.
     * @param projectPath project path.
     * @param outputDirectories project output directories.
     * @param devSettings development mode settings.
     */
    public Reloader( Play3Builder buildLink, ClassLoader baseLoader, File projectPath,
                     List<File> outputDirectories, Map<String, String> devSettings )
    {
        this.buildLink = buildLink;
        this.baseLoader = baseLoader;
        this.projectPath = projectPath;
        this.outputDirectories = outputDirectories;
        this.devSettings = devSettings;
    }

    /**
     * Contrary to its name, this doesn't necessarily reload the app. It is invoked on every request, and will only
     * trigger a reload of the app if something has changed.
     *
     * Since this communicates across classloaders, it must return only simple objects.
     *
     * @return Either
     *         <ul>
     *         <li>Throwable - If something went wrong (eg, a compile error).</li>
     *         <li>ClassLoader - If the classloader has changed, and the application should be reloaded.</li>
     *         <li>null - If nothing changed.</li>
     *         </ul>
     */
    @Override /* BuildLink interface */
    public synchronized Object reload()
    {
        Object result = null;
        try
        {
            boolean reloadRequired = buildLink.build();

            if ( reloadRequired )
            {
                int version = ++classLoaderVersion;
                String name = "ReloadableClassLoader(v" + version + ")";
                currentApplicationClassLoader =
                    new DelegatedResourcesClassLoader( name, toUrls( outputDirectories ), baseLoader );
                result = currentApplicationClassLoader;
            }
        }
        catch ( MalformedURLException e )
        {
            throw new UnexpectedException( "Unexpected reloader exception", e );
        }
        catch ( Play3BuildFailure e )
        {
            result =
                new CompilationException( e.getMessage(), e.line(), e.position(),
                                          e.source() != null ? e.source().getAbsolutePath() : null, e.input() );
        }
        catch ( Play3BuildError e )
        {
            result = new UnexpectedException( e.getMessage(), e.getCause() );
        }

        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override /* BuildLink interface */
    public Map<String, String> settings()
    {
        return devSettings;
    }

    /**
     * {@inheritDoc}
     */
    @Override /* BuildLink interface */
    public void forceReload()
    {
        buildLink.forceReload();
    }

    /**
     * {@inheritDoc}
     */
    @Override /* BuildLink interface */
    public Object[] findSource( String className, Integer line )
    {
        return buildLink.findSource( className, line );
    }

    /**
     * {@inheritDoc}
     */
    @Override /* BuildLink interface */
    public File projectPath()
    {
        return projectPath;
    }

    void close()
    {
        currentApplicationClassLoader = null;
    }

    URLClassLoader getClassLoader()
    {
        return currentApplicationClassLoader;
    }

    /**
     * Converts files to URLs.
     * 
     * @param cp class path files.
     * @return class path URLs.
     * @throws MalformedURLException when a file cannot be converted to a URL.
     */
    public static URL[] toUrls( List<File> cp )
        throws MalformedURLException
    {
        URL[] result = new URL[cp.size()];
        for ( int i = 0; i < cp.size(); i++ )
        {
            File file = cp.get( i );
            result[i] = file.toURI().toURL();
        }
        return result;
    }

}
