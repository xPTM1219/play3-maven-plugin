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

package com.google.code.play3.provider.play30;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import scala.collection.JavaConverters;
import scala.collection.immutable.Seq;
import scala.util.Either;

import play.routes.compiler.InjectedRoutesGenerator$;
import play.routes.compiler.RoutesCompilationError;
import play.routes.compiler.RoutesCompiler;
import play.routes.compiler.RoutesGenerator;

import com.google.code.play3.provider.api.Play3RoutesCompiler;
import com.google.code.play3.provider.api.RoutesCompilationException;

/**
 * Play! 3.0.x routes compiler.
 */
public class Play30RoutesCompiler
    implements Play3RoutesCompiler
{
    private static final String[] javaAdditionalImports = new String[] { "controllers.Assets.Asset", "play.libs.F" };

    private static final String[] scalaAdditionalImports = new String[] { "controllers.Assets.Asset" };

    private static final String[] supportedGenerators = new String[] { "injected", "static" };

    private File outputDirectory;

    private String generator;

    private List<String> additionalImports;

    /**
     * {@inheritDoc}
     */
    @Override
    public String getCustomOutputDirectoryName()
    {
        return "routes";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDefaultNamespace()
    {
        return "router";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getMainRoutesFileName()
    {
        return "Routes.scala";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String[] getSupportedGenerators()
    {
        return supportedGenerators;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> getDefaultJavaImports()
    {
        return Arrays.asList( javaAdditionalImports );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> getDefaultScalaImports()
    {
        return Arrays.asList( scalaAdditionalImports );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setOutputDirectory( File outputDirectory )
    {
        this.outputDirectory = outputDirectory;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setGenerator( String generator )
    {
        if ( Arrays.asList( supportedGenerators ).contains( generator ) )
        {
            this.generator = generator;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setAdditionalImports( List<String> additionalImports )
    {
        this.additionalImports = additionalImports;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void compile( File routesFile )
        throws RoutesCompilationException
    {
        RoutesGenerator routesGenerator = InjectedRoutesGenerator$.MODULE$;
        if ( "static".equals( generator ) )
        {
            //TODO warning, that static router is not supported anymore
            //routesGenerator = StaticRoutesGenerator$.MODULE$;
        }
        RoutesCompiler.RoutesCompilerTask routesCompilerTask =
            new RoutesCompiler.RoutesCompilerTask( routesFile, JavaConverters.asScalaBuffer( additionalImports ).toSeq(),
                                                   true, true, false, false ); // TODO - should be parametrizable in the future
        Either<Seq<RoutesCompilationError>, Seq<File>> result =
            RoutesCompiler.compile( routesCompilerTask, routesGenerator, outputDirectory );
        if ( result.isLeft() )
        {
            RoutesCompilationError e = result.left().get().apply( 0 );
            int line = e.line().isDefined() ? ( (Number) e.line().get() ).intValue() : 0;
            int column = e.column().isDefined() ? ( (Number) e.column().get() ).intValue() : 0;
            throw new RoutesCompilationException( e.source(), e.message(), line, column );
        }
    }

}
