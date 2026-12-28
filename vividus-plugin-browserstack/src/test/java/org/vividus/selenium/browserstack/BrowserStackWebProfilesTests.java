/*
 * Copyright 2019-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.vividus.selenium.browserstack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;

class BrowserStackWebProfilesTests
{
    private static final String CAPABILITIES = "selenium.grid.capabilities.bstack:options.";
    private static final String PROFILE_PATH = "/properties/profile/browserstack/web/";
    private static final String OS = CAPABILITIES + "os";
    private static final String OS_VERSION = CAPABILITIES + "osVersion";
    private static final String RESOLUTION = CAPABILITIES + "resolution";

    @Test
    void shouldConfigureDesktopCapabilities() throws IOException
    {
        Properties properties = loadProfile("desktop");

        assertEquals("#{'${selenium.grid.platform-name}'.equals('macOS') ? 'OS X' : '${selenium.grid.platform-name}'}",
                properties.getProperty(OS));
        assertEquals("#{'${selenium.grid.platform-version}'.equals('13') ? 'Ventura'"
                + " : '${selenium.grid.platform-version}'}",
                properties.getProperty(OS_VERSION));
        assertEquals("${selenium.grid.screen-resolution}", properties.getProperty(RESOLUTION));
        assertCommonProperties(properties);
    }

    @Test
    void shouldNotConfigureDesktopCapabilitiesForPhone() throws IOException
    {
        Properties properties = loadProfile("phone");

        assertFalse(properties.containsKey(OS));
        assertFalse(properties.containsKey(OS_VERSION));
        assertFalse(properties.containsKey(RESOLUTION));
        assertEquals("${selenium.grid.device-name}", properties.getProperty(CAPABILITIES + "deviceName"));
        assertCommonProperties(properties);
    }

    private void assertCommonProperties(Properties properties)
    {
        assertEquals("#{${selenium.grid.enabled} ? ',browserstack' : ''}",
                properties.getProperty("spring.profiles.additional"));
        assertEquals("${selenium.grid.idle-timeout}", properties.getProperty(CAPABILITIES + "idleTimeout"));
        assertEquals("false", properties.getProperty(CAPABILITIES + "local"));
        assertEquals("https://api.browserstack.com/automate", properties.getProperty("browserstack.api.endpoint"));
    }

    private Properties loadProfile(String profile) throws IOException
    {
        Properties properties = new Properties();
        try (InputStream common = getClass().getResourceAsStream(PROFILE_PATH + "profile.properties");
                InputStream specific = getClass().getResourceAsStream(PROFILE_PATH + profile + "/profile.properties"))
        {
            properties.load(common);
            properties.load(specific);
        }
        return properties;
    }
}
