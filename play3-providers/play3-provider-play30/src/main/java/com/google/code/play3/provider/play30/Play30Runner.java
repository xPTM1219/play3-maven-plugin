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

import com.google.code.play3.provider.api.Play3DevServer;
import com.google.code.play3.provider.api.Play3Runner;
import com.google.code.play3.provider.api.Play3RunnerConfiguration;

/**
 * Play! 3.0.x runner.
 */
public class Play30Runner
    implements Play3Runner
{
    private static final String PROD_SERVER_MAIN_CLASS = "play.core.server.ProdServerStart";

    /**
     * {@inheritDoc}
     */
    @Override
    public String getServerMainClass()
    {
        return PROD_SERVER_MAIN_CLASS;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supportsRunInDevMode()
    {
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getPlayDocsModuleId( String scalaBinaryVersion, String playVersion )
    {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Play3DevServer runInDevMode( Play3RunnerConfiguration configuration )
        throws Throwable
    {
        throw new UnsupportedOperationException( "Dev mode is not implemented yet" );
    }

}
