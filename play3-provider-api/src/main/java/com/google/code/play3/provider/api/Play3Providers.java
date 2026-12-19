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

package com.google.code.play3.provider.api;

/**
 * Helper for selecting the Play! 3.x provider.
 *
 * @author <a href="mailto:gslowikowski@gmail.com">Grzegorz Slowikowski</a>
 */
public class Play3Providers
{
    private Play3Providers()
    {
    }

    /**
     * Returns the default provider identifier for the given Play! version.
     *
     * @param playVersion Play! version
     * @return provider identifier, {@code play30} for Play! 3.0.x and as the default
     */
    public static String getDefaultProviderId( String playVersion )
    {
        String result = null;
        if ( playVersion != null && !playVersion.isEmpty() )
        {
            if ( playVersion.startsWith( "3.0." ) || playVersion.startsWith( "3.0-" ) )
            {
                result = "play30";
            }
        }
        if ( result == null )
        {
            result = "play30";
        }
        return result;
    }

}
