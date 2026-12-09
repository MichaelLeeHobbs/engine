/*
 * Copyright (c) Mirth Corporation. All rights reserved.
 * 
 * http://www.mirthcorp.com
 * 
 * The software in this package is published under the terms of the MPL license a copy of which has
 * been included with this distribution in the LICENSE.txt file.
 */

package com.mirth.connect.donkey.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Calendar;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.mirth.connect.donkey.model.channel.DeployedState;
import com.mirth.connect.donkey.model.channel.DestinationConnectorProperties;
import com.mirth.connect.donkey.model.channel.DestinationConnectorPropertiesInterface;
import com.mirth.connect.donkey.model.channel.MetaDataColumnException;
import com.mirth.connect.donkey.model.channel.MetaDataColumnType;
import com.mirth.connect.donkey.model.message.ConnectorMessage;
import com.mirth.connect.donkey.model.message.ContentType;
import com.mirth.connect.donkey.model.message.Message;
import com.mirth.connect.donkey.model.message.MessageContent;
import com.mirth.connect.donkey.model.message.RawMessage;
import com.mirth.connect.donkey.server.Donkey;
import com.mirth.connect.donkey.server.StartException;
import com.mirth.connect.donkey.server.channel.Channel;
import com.mirth.connect.donkey.server.channel.ChannelException;
import com.mirth.connect.donkey.server.channel.DestinationChainProvider;
import com.mirth.connect.donkey.server.channel.DestinationConnector;
import com.mirth.connect.donkey.server.channel.DispatchResult;
import com.mirth.connect.donkey.server.channel.SourceConnector;
import com.mirth.connect.donkey.server.channel.StorageSettings;
import com.mirth.connect.donkey.server.controllers.ChannelController;
import com.mirth.connect.donkey.test.util.TestChannel;
import com.mirth.connect.donkey.test.util.TestDestinationConnector;
import com.mirth.connect.donkey.test.util.TestFilterTransformer;
import com.mirth.connect.donkey.test.util.TestPostProcessor;
import com.mirth.connect.donkey.test.util.TestPreProcessor;
import com.mirth.connect.donkey.test.util.TestSourceConnector;
import com.mirth.connect.donkey.test.util.TestUtils;
import com.mirth.connect.donkey.test.util.TestUtils.MessageStorageMode;

public class ChannelTests {
    final public static int TEST_SIZE = 50;

    private static String channelId = TestUtils.DEFAULT_CHANNEL_ID;
    private static String channelName = TestUtils.DEFAULT_CHANNEL_ID;
    private static String serverId = TestUtils.DEFAULT_SERVER_ID;
    private static String testMessage = TestUtils.TEST_HL7_MESSAGE;

    @BeforeClass
    final public static void beforeClass() throws StartException {
        Donkey donkey = Donkey.getInstance();
        donkey.startEngine(TestUtils.getDonkeyTestConfiguration());
    }

    @AfterClass
    final public static void afterClass() throws StartException {
        Donkey.getInstance().stopEngine();
    }

    /*
     * Deploys a channel, asserts that: - The channel was successfully deployed - The channel is not
     * running - The source connector was successfully deployed - The source connector is not
     * running - Each destination connector was successfully deployed - Each destination connector
     * is not running Then sends messages and asserts that: - Each message is not received by the
     * source connector
     */
    @Test
    public final void testDeployChannel() throws Exception {
        TestChannel channel = (TestChannel) TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestSourceConnector sourceConnector = (TestSourceConnector) channel.getSourceConnector();

        channel.deploy();

        assertTrue(channel.isDeployed());
        assertFalse(channel.getCurrentState() == DeployedState.STARTED);
        assertTrue(sourceConnector.isDeployed());
        assertFalse(sourceConnector.getCurrentState() != DeployedState.STOPPED);

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            for (DestinationConnector destinationConnector : chain.getDestinationConnectors().values()) {
                if (destinationConnector.isEnabled()) {
                    assertTrue(((TestDestinationConnector) destinationConnector).isDeployed());
                    assertFalse(destinationConnector.getCurrentState() != DeployedState.STOPPED);
                }
            }
        }

        channel.undeploy();
    }

    /*
     * Deploys and undeploys a channel, asserts that: - The channel was successfully undeployed -
     * The channel is not running - The source connector was successfully undeployed - The source
     * connector is not running - Each destination connector was successfully undeployed - Each
     * destination connector is not running Then sends messages and asserts that: - Each message is
     * not received by the source connector
     */
    @Test
    public final void testUndeployChannel() throws Exception {
        TestChannel channel = (TestChannel) TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestSourceConnector sourceConnector = (TestSourceConnector) channel.getSourceConnector();

        channel.deploy();
        channel.undeploy();

        assertFalse(channel.isDeployed());
        assertFalse(channel.getCurrentState() == DeployedState.STARTED);
        assertFalse(sourceConnector.isDeployed());
        assertFalse(sourceConnector.getCurrentState() != DeployedState.STOPPED);

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            for (DestinationConnector destinationConnector : chain.getDestinationConnectors().values()) {
                if (destinationConnector.isEnabled()) {
                    assertFalse(((TestDestinationConnector) destinationConnector).isDeployed());
                    assertFalse(destinationConnector.getCurrentState() != DeployedState.STOPPED);
                }
            }
        }
    }

    /*
     * Deploys, starts and pauses a channel, asserts that: - The source connector is not running
     * Then sends messages and asserts that: - Each message is not received by the destination
     * connectors
     */
    @Test
    public final void testPauseChannel() throws Exception {
        Channel channel = TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestSourceConnector sourceConnector = (TestSourceConnector) channel.getSourceConnector();

        channel.deploy();
        channel.start(null);
        channel.pause();

        assertFalse(sourceConnector.getCurrentState() != DeployedState.STOPPED);

        ChannelException exception = null;

        try {
            sourceConnector.readTestMessage(testMessage);
        } catch (ChannelException e) {
            exception = e;
        }

        assertNotNull(exception);
        Thread.sleep(1000);

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            for (DestinationConnector destinationConnector : chain.getDestinationConnectors().values()) {
                if (destinationConnector.isEnabled()) {
                    assertEquals(((TestDestinationConnector) destinationConnector).getMessageIds().size(), 0);
                }
            }
        }

        channel.stop();
        channel.undeploy();
    }

    /*
     * Deploys and starts a channel, sends messages, stops the channel and asserts that: - The
     * channel is not running - The source connector is not running - Each destination connector is
     * not running - Each message is received by each destination connector Then sends messages and
     * asserts that: - Each dispatch returns a null MessageResponse
     */
    @Test
    public final void testStopChannel() throws Exception {
        Channel channel = TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestSourceConnector sourceConnector = (TestSourceConnector) channel.getSourceConnector();

        channel.deploy();
        channel.start(null);

        for (int i = 1; i <= TEST_SIZE; i++) {
            sourceConnector.readTestMessage(testMessage);
        }

        channel.stop();
        assertFalse(channel.getCurrentState() == DeployedState.STARTED);
        assertFalse(sourceConnector.getCurrentState() != DeployedState.STOPPED);

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            for (DestinationConnector destinationConnector : chain.getDestinationConnectors().values()) {
                if (destinationConnector.isEnabled()) {
                    assertFalse(destinationConnector.getCurrentState() != DeployedState.STOPPED);
                    assertEquals(((TestDestinationConnector) destinationConnector).getMessageIds().size(), TEST_SIZE);
                }
            }
        }

        ChannelException exception = null;

        try {
            assertNull(sourceConnector.readTestMessage(testMessage));
        } catch (ChannelException e) {
            exception = e;
        }

        assertNotNull(exception);
        channel.undeploy();
    }

    /*
     * Deploys and starts a channel, sends messages, stops the channel and asserts that: - The
     * channel is not running - The source connector is not running - Each destination connector is
     * not running - Each message is received by the source connector Then sends messages and
     * asserts that: - Each dispatch returns a null MessageResponse
     */
    @Test
    public final void testHardStop() throws Exception {
        Channel channel = TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestSourceConnector sourceConnector = (TestSourceConnector) channel.getSourceConnector();

        channel.deploy();
        channel.start(null);

        for (int i = 1; i <= TEST_SIZE; i++) {
            sourceConnector.readTestMessage(testMessage);
        }

        channel.halt();
        assertFalse(channel.getCurrentState() == DeployedState.STARTED);
        assertFalse(sourceConnector.getCurrentState() != DeployedState.STOPPED);

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            for (DestinationConnector destinationConnector : chain.getDestinationConnectors().values()) {
                if (destinationConnector.isEnabled()) {
                    assertFalse(destinationConnector.getCurrentState() != DeployedState.STOPPED);
                }
            }
        }

        assertEquals(sourceConnector.getMessageIds().size(), TEST_SIZE);

        ChannelException exception = null;

        try {
            assertNull(sourceConnector.readTestMessage(testMessage));
        } catch (ChannelException e) {
            exception = e;
        }

        assertNotNull(exception);
        channel.undeploy();
    }

    /*
     * Creates a channel and asserts that: - The channel exists Then removes the channel and asserts
     * that: - The channel does not exist
     */
    @Test
    public final void testControllerRemoveChannel() throws Exception {
        ChannelController channelController = ChannelController.getInstance();

        // Create Channel
        TestUtils.createDefaultChannel(channelId, serverId, false, 1, 1);
        TestUtils.assertChannelExists(channelId);

        // Delete Channel
        channelController.removeChannel(channelId);
        TestUtils.assertChannelDoesNotExist(channelId);
    }

    @Test
    public final void testMetaDataCasting() throws MetaDataColumnException {
        MetaDataColumnType columnType = MetaDataColumnType.BOOLEAN;
        Boolean booleanValue = (Boolean) columnType.castValue("TRUE");
        assertEquals(Boolean.TRUE, booleanValue);
        booleanValue = (Boolean) columnType.castValue("FALSE");
        assertEquals(Boolean.FALSE, booleanValue);

        columnType = MetaDataColumnType.NUMBER;
        BigDecimal bigDecimalValue = (BigDecimal) columnType.castValue("1.0234567890123456789");
        assertEquals(new BigDecimal("1.0234567890123456789"), bigDecimalValue);

        columnType = MetaDataColumnType.STRING;
        String stringValue = (String) columnType.castValue(" test !@# String 123 ");
        assertEquals(" test !@# String 123 ", stringValue);

        columnType = MetaDataColumnType.TIMESTAMP;
        Calendar dateValue = (Calendar) columnType.castValue("2010-01-02 13:01:02");
        assertEquals("13 01 02 01 02 2010", new SimpleDateFormat("HH mm ss MM dd yyyy").format(dateValue.getTimeInMillis()));
    }

    /*
     * Create a new test channel Process a source message with a metadata ID of 1, assert that: - An
     * InvalidConnectorMessageState exception is thrown
     * 
     * Process a source message with a status other than RECEIVED, assert that: - An
     * InvalidConnectorMessageState exception is thrown
     * 
     * Process a valid source message, and assert that: - The pre-processor was run - The processed
     * raw content was stored - The filter/transformer was run - The transformed/encoded content was
     * stored - Initial messages were created for each destination chain - The message processed
     * through at least the first destination connector for each chain - The post-processor was run
     * - The final transaction was created
     */
    @Test
    public final void testProcess() throws Exception {
        TestChannel channel = (TestChannel) TestUtils.createDefaultChannel(channelId, serverId);

        channel.deploy();
        channel.start(null);

        ConnectorMessage sourceMessage = TestUtils.createAndStoreNewMessage(new RawMessage(testMessage), channelId, channelName, serverId).getConnectorMessages().get(0);

        Message message = null;

        message = channel.process(sourceMessage, false);

        // Assert that the message was run through the pre-processor
        assertTrue(((TestPreProcessor) channel.getPreProcessor()).isProcessed());

        // Assert that the processed raw content was stored
        TestUtils.assertMessageContentExists(sourceMessage.getProcessedRaw());

        // Assert that the FilterTransformer was run
        assertTrue(((TestFilterTransformer) channel.getSourceConnector().getFilterTransformerExecutor().getFilterTransformer()).isTransformed());

        // Assert that the transformed/encoded content was stored
        TestUtils.assertMessageContentExists(sourceMessage.getTransformed());
        TestUtils.assertMessageContentExists(sourceMessage.getEncoded());

        for (DestinationChainProvider chain : channel.getDestinationChainProviders()) {
            Integer firstId = null;
            for (Integer metaDataId : chain.getDestinationConnectors().keySet()) {
                if (firstId == null || metaDataId < firstId) {
                    firstId = metaDataId;
                }
            }
            // Assert that messages were created for each destination chain
            TestUtils.assertConnectorMessageExists(message.getConnectorMessages().get(firstId), false);
            // Assert that the message processed through at least the first destination connector for each chain
            assertTrue(((TestDestinationConnector) chain.getDestinationConnectors().get(firstId)).getMessageIds().size() > 0);
        }

        // Assert that the message was run through the post-processor
        assertTrue(((TestPostProcessor) channel.getPostProcessor()).isProcessed());

        channel.stop();
        channel.undeploy();
    }

    @Test
    public final void testContentRemoval() throws Exception {
        testContentRemoval(false, false);
        testContentRemoval(true, false);
    }

    private void testContentRemoval(boolean removeContentOnCompletion, boolean useQueue) throws Exception {
        TestChannel channel = (TestChannel) TestUtils.createDefaultChannel(channelId, serverId);
        channel.getStorageSettings().setRemoveContentOnCompletion(removeContentOnCompletion);

        if (useQueue) {
            DestinationConnectorProperties destinationConnectorProperties = ((DestinationConnectorPropertiesInterface) channel.getDestinationConnector(1).getConnectorProperties()).getDestinationConnectorProperties();
            destinationConnectorProperties.setQueueEnabled(true);
            destinationConnectorProperties.setSendFirst(false);
        }

        SourceConnector sourceConnector = channel.getSourceConnector();

        channel.deploy();
        channel.start(null);

        DispatchResult dispatchResult = sourceConnector.dispatchRawMessage(new RawMessage(testMessage));
        sourceConnector.finishDispatch(dispatchResult);

        // if queueing, give the queue time to flush out
        if (useQueue) {
            Thread.sleep(1000);
        }

        channel.stop();
        channel.undeploy();

        for (ConnectorMessage connectorMessage : dispatchResult.getProcessedMessage().getConnectorMessages().values()) {
            boolean foundContent = false;

            for (ContentType contentType : ContentType.getMessageTypes()) {
                MessageContent messageContent = connectorMessage.getMessageContent(contentType);

                if (messageContent != null && (messageContent.getMetaDataId() == 0 || messageContent.getContentType() != ContentType.RAW)) {
                    foundContent = true;

                    if (removeContentOnCompletion) {
                        TestUtils.assertMessageContentDoesNotExist(messageContent);
                    } else {
                        TestUtils.assertMessageContentExists(messageContent);
                    }
                }
            }

            assertTrue(foundContent);
        }
    }

    @Test
    public final void testContentStorageDevelopment() throws Exception {
        testContentStorageSettings(TestUtils.getStorageSettings(MessageStorageMode.DEVELOPMENT));
    }

    @Test
    public final void testContentStorageProduction() throws Exception {
        testContentStorageSettings(TestUtils.getStorageSettings(MessageStorageMode.PRODUCTION));
    }

    private void testContentStorageSettings(StorageSettings storageSettings) throws Exception {
        TestChannel channel = (TestChannel) TestUtils.createDefaultChannel(channelId, serverId);
        channel.setStorageSettings(storageSettings);
        SourceConnector sourceConnector = channel.getSourceConnector();

        channel.deploy();
        channel.start(null);

        DispatchResult dispatchResult = sourceConnector.dispatchRawMessage(new RawMessage(testMessage));
        sourceConnector.finishDispatch(dispatchResult);

        channel.stop();
        channel.undeploy();

        ConnectorMessage sourceMessage = dispatchResult.getProcessedMessage().getConnectorMessages().get(0);
        ConnectorMessage destinationMessage = dispatchResult.getProcessedMessage().getConnectorMessages().get(1);

        assertNotNull(sourceMessage);
        assertNotNull(destinationMessage);

        if (storageSettings.isStoreRaw()) {
            TestUtils.assertMessageContentExists(sourceMessage.getRaw());
        } else {
            TestUtils.assertMessageContentDoesNotExist(sourceMessage.getRaw());
        }

        if (storageSettings.isStoreProcessedRaw()) {
            TestUtils.assertMessageContentExists(sourceMessage.getProcessedRaw());
        } else {
            TestUtils.assertMessageContentDoesNotExist(sourceMessage.getProcessedRaw());
        }

        if (storageSettings.isStoreTransformed()) {
            TestUtils.assertMessageContentExists(sourceMessage.getTransformed());
            TestUtils.assertMessageContentExists(destinationMessage.getTransformed());
        } else {
            TestUtils.assertMessageContentDoesNotExist(sourceMessage.getTransformed());
            TestUtils.assertMessageContentDoesNotExist(destinationMessage.getTransformed());
        }

        if (storageSettings.isStoreSourceEncoded()) {
            TestUtils.assertMessageContentExists(sourceMessage.getEncoded());
        } else {
            TestUtils.assertMessageContentDoesNotExist(sourceMessage.getEncoded());
        }

        if (storageSettings.isStoreSent()) {
            TestUtils.assertMessageContentExists(destinationMessage.getSent());
        } else {
            TestUtils.assertMessageContentDoesNotExist(new MessageContent(channelId, dispatchResult.getMessageId(), 1, ContentType.SENT, null, null, false));
        }

        if (storageSettings.isStoreResponse()) {
            TestUtils.assertMessageContentExists(destinationMessage.getResponse());
        } else {
            TestUtils.assertMessageContentDoesNotExist(destinationMessage.getResponse());
        }

        if (storageSettings.isStoreResponseTransformed()) {
            TestUtils.assertMessageContentExists(destinationMessage.getResponseTransformed());
        } else {
            TestUtils.assertMessageContentDoesNotExist(destinationMessage.getResponseTransformed());
        }

        if (storageSettings.isStoreProcessedResponse()) {
            TestUtils.assertMessageContentExists(destinationMessage.getProcessedResponse());
        } else {
            TestUtils.assertMessageContentDoesNotExist(destinationMessage.getProcessedResponse());
        }
    }
}
