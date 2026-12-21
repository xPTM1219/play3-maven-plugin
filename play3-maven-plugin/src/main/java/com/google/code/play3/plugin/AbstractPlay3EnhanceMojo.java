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

/**
 * Abstract base class for Play&#33; enhancement Mojos.
 *
 * @author <a href="mailto:gslowikowski@gmail.com">Grzegorz Slowikowski</a>
 * @since 1.0.0
 */
public abstract class AbstractPlay3EnhanceMojo
    extends AbstractPlay3Mojo
{

    /**
     * Returns a timestamp file in the build target directory.
     *
     * @param fileName file name
     * @return timestamp file location
     */
    protected File getTimestampFile( String fileName )
    {
        return new File( project.getBuild().getDirectory(), fileName );
    }

}
