// SPDX-License-Identifier: MPL-2.0
// SPDX-FileCopyrightText: Open Integration Engine Contributors

package com.mirth.connect.donkey.server.event;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import com.mirth.connect.donkey.model.event.ConnectionStatusEventType;

public class ConnectorCountEventTest {

    @Test
    public void maximumConstructorLeavesIncrementUnset() {
        ConnectorCountEvent event = new ConnectorCountEvent("channel", 1, "Source", ConnectionStatusEventType.IDLE, "info", Integer.valueOf(10));

        assertEquals(Integer.valueOf(10), event.getMaximum());
        assertNull(event.isIncrement());
    }

    @Test
    public void incrementConstructorLeavesMaximumUnset() {
        ConnectorCountEvent increment = new ConnectorCountEvent("channel", 1, "Source", ConnectionStatusEventType.CONNECTED, "info", Boolean.TRUE);
        ConnectorCountEvent decrement = new ConnectorCountEvent("channel", 1, "Source", ConnectionStatusEventType.DISCONNECTED, "info", Boolean.FALSE);

        assertEquals(Boolean.TRUE, increment.isIncrement());
        assertNull(increment.getMaximum());
        assertEquals(Boolean.FALSE, decrement.isIncrement());
        assertNull(decrement.getMaximum());
    }
}
