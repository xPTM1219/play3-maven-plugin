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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import scala.Option;
import scala.collection.JavaConverters;
import scala.collection.Seq;
import scala.io.Codec;

import play.twirl.compiler.TemplateCompilationError;
import play.twirl.compiler.TwirlCompiler;

import com.google.code.play3.provider.api.Play3TemplateCompiler;
import com.google.code.play3.provider.api.TemplateCompilationException;

/**
 * Play! 3.0.x templates compiler.
 */
public class Play30TemplateCompiler
    implements Play3TemplateCompiler
{
    private static final String SCALA_VERSION = "2.13";

    private static final String[] templateExts = {
        "html",
        "txt",
        "xml",
        "js" };

    private static final String[] formatterTypes = {
        "play.twirl.api.HtmlFormat",
        "play.twirl.api.TxtFormat",
        "play.twirl.api.XmlFormat",
        "play.twirl.api.JavaScriptFormat" };

    private static final String[] constructorAnnotations = {
        "@jakarta.inject.Inject()"
    };

    // Copied from play.TemplateImports in play-build-link.
    private static final List<String> defaultTemplateImports =
        Collections.unmodifiableList( Arrays.asList(
            "models._",
            "controllers._",
            "play.api.i18n._",
            "views.%format%._",
            "play.api.templates.PlayMagic._" ) );

    private static final List<String> minimalJavaTemplateImports;

    private static final List<String> defaultJavaTemplateImports;

    private static final List<String> defaultScalaTemplateImports;

    static
    {
        List<String> minimalJavaImports = new ArrayList<String>( defaultTemplateImports );
        minimalJavaImports.add( "java.lang._" );
        minimalJavaImports.add( "java.util._" );
        minimalJavaImports.add( "play.core.j.PlayMagicForJava._" );
        minimalJavaImports.add( "play.mvc._" );
        minimalJavaImports.add( "play.api.data.Field" );
        minimalJavaImports.add( "scala.jdk.CollectionConverters._" );
        minimalJavaTemplateImports = Collections.unmodifiableList( minimalJavaImports );

        List<String> defaultJavaImports = new ArrayList<String>( minimalJavaTemplateImports );
        defaultJavaImports.add( "play.data._" );
        defaultJavaImports.add( "play.core.j.PlayFormsMagicForJava._" );
        defaultJavaTemplateImports = Collections.unmodifiableList( defaultJavaImports );

        List<String> scalaImports = new ArrayList<String>( defaultTemplateImports );
        scalaImports.add( "play.api.mvc._" );
        scalaImports.add( "play.api.data._" );
        defaultScalaTemplateImports = Collections.unmodifiableList( scalaImports );
    }

    private File sourceDirectory;

    private File outputDirectory;

    private List<String> additionalImports;

    /**
     * {@inheritDoc}
     */
    @Override
    public String getCustomOutputDirectoryName()
    {
        return "twirl";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setSourceDirectory( File sourceDirectory )
    {
        this.sourceDirectory = sourceDirectory;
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
    public List<String> getDefaultJavaImports()
    {
        return getDefaultImports( minimalJavaTemplateImports );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> getDefaultScalaImports()
    {
        return getDefaultImports( defaultScalaTemplateImports );
    }

    private List<String> getDefaultImports( List<String> playImports )
    {
        List<String> twirlDefaultImports =
            JavaConverters.seqAsJavaList( TwirlCompiler.defaultImports( SCALA_VERSION ) );
        List<String> defaultImports = new ArrayList<String>( twirlDefaultImports.size() + playImports.size() );
        defaultImports.addAll( twirlDefaultImports );
        defaultImports.addAll( playImports );
        return Collections.unmodifiableList( defaultImports );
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
    public File compile( File templateFile )
        throws TemplateCompilationException
    {
        File result = null;

        String fileName = templateFile.getName();
        String ext = fileName.substring( fileName.lastIndexOf( '.' ) + 1 );
        int index = getTemplateExtIndex( ext );
        if ( index >= 0 )
        {
            String formatterType = formatterTypes[index];
            Seq<String> additionalImportsSeq = getAdditionalImports( ext );
            Seq<String> constructorAnnotationsSeq =
                JavaConverters.asScalaBuffer( Arrays.asList( constructorAnnotations ) ).toSeq();
            try
            {
                Option<File> resultOption =
                    TwirlCompiler.compile( templateFile, sourceDirectory, outputDirectory, formatterType,
                                           additionalImportsSeq, constructorAnnotationsSeq,
                                           Codec.apply( "UTF-8" )/* codec */, false/* inclusiveDot */ );
                result = resultOption.isDefined() ? resultOption.get() : null;
            }
            catch ( TemplateCompilationError e )
            {
                throw new TemplateCompilationException( e.source(), e.message(), e.line(), e.column() );
            }
        }
        return result;
    }

    private int getTemplateExtIndex( String ext )
    {
        int result = -1;
        for ( int i = 0; i < templateExts.length; i++ )
        {
            if ( templateExts[i].equals( ext ) )
            {
                result = i;
                break;
            }
        }
        return result;
    }

    private Seq<String> getAdditionalImports( String format )
    {
        List<String> formattedAdditionalImports = new ArrayList<String>( additionalImports.size() );
        for ( String additionalImport : additionalImports )
        {
            formattedAdditionalImports.add( additionalImport.replace( "%format%", format ) );
        }
        return JavaConverters.asScalaBuffer( formattedAdditionalImports ).toSeq();
    }

}
