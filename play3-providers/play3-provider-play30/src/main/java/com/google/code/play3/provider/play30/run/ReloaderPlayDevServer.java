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

import java.io.IOException;

import play.core.server.ReloadableServer;

import com.google.code.play3.provider.api.Play3DevServer;

/**
 * Play! development server wrapper that stops the server and closes the reloader.
 */
public class ReloaderPlayDevServer
    implements Play3DevServer
{
    private ReloadableServer server;

    private Reloader reloader;

    /**
     * Creates reloader Play! development server.
     * 
     * @param server reloadable Play! server.
     * @param reloader reloader.
     */
    public ReloaderPlayDevServer( ReloadableServer server, Reloader reloader )
    {
        this.server = server;
        this.reloader = reloader;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void close()
        throws IOException
    {
        server.stop();
        reloader.close();
    }

}
