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

import com.google.code.play3.provider.api.Play3CoffeescriptCompiler;
import com.google.code.play3.provider.api.Play3EbeanEnhancer;
import com.google.code.play3.provider.api.Play3JavaEnhancer;
import com.google.code.play3.provider.api.Play3JavascriptCompiler;
import com.google.code.play3.provider.api.Play3LessCompiler;
import com.google.code.play3.provider.api.Play3Provider;
import com.google.code.play3.provider.api.Play3RoutesCompiler;
import com.google.code.play3.provider.api.Play3Runner;
import com.google.code.play3.provider.api.Play3TemplateCompiler;

import org.codehaus.plexus.component.annotations.Component;

/**
 * Plugin provider for Play&#33; 3.0.x.
 */
@Component( role = Play3Provider.class, hint = "play30", description = "Play! 3.0.x" )
public class Play30Provider
    implements Play3Provider
{
    /**
     * {@inheritDoc}
     */
    @Override
    public Play3LessCompiler getLessCompiler()
    {
        return new Play30LessCompiler();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3CoffeescriptCompiler getCoffeescriptCompiler()
    {
        return new Play30CoffeescriptCompiler();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3JavascriptCompiler getJavascriptCompiler()
    {
        return new Play30JavascriptCompiler();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3RoutesCompiler getRoutesCompiler()
    {
        return new Play30RoutesCompiler();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3TemplateCompiler getTemplatesCompiler()
    {
        return new Play30TemplateCompiler();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3JavaEnhancer getEnhancer()
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3EbeanEnhancer getEbeanEnhancer()
    {
        return new Play30EbeanEnhancer();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3Runner getRunner()
    {
        return new Play30Runner();
    }

}
