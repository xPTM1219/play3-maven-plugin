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

import org.apache.maven.execution.MavenSession;
import org.apache.maven.lifecycle.LifecycleExecutor;

/**
 * Runs a Maven build in a separate thread for development mode rebuilds.
 */
public class MavenPlay3BuilderRunnable
    implements Runnable
{
    private LifecycleExecutor lifecycleExecutor;

    private MavenSession session;

    /**
     * Creates Maven builder runnable.
     *
     * @param lifecycleExecutor Maven lifecycle executor
     * @param session Maven session to execute
     */
    public MavenPlay3BuilderRunnable( LifecycleExecutor lifecycleExecutor, MavenSession session )
    {
        this.lifecycleExecutor = lifecycleExecutor;
        this.session = session;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void run()
    {
        lifecycleExecutor.execute( session );
    }
}
