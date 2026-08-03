package org.alfresco.counters.countertool.action;

import org.alfresco.counters.countertool.service.CounterService;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.action.ParameterDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SetCounterValueActionExecuterTest {

    private static final String CM_URI = "http://www.alfresco.org/model/content/1.0";

    private CounterService counterService;
    private NodeService nodeService;
    private NamespaceService namespaceService;
    private SetCounterValueActionExecuter executer;

    @Before
    public void setUp() {
        counterService = mock(CounterService.class);
        nodeService = mock(NodeService.class);
        namespaceService = mock(NamespaceService.class);
        executer = new SetCounterValueActionExecuter();
        executer.setCounterService(counterService);
        executer.setNodeService(nodeService);
        executer.setNamespaceService(namespaceService);
    }

    @Test
    public void testExecuteImpl_writesFormattedCounterValueToTargetProperty() {
        NodeRef node = new NodeRef("workspace://SpacesStore/node-1");
        when(namespaceService.getNamespaceURI("cm")).thenReturn(CM_URI);
        when(counterService.getNextFormattedValue("invoice")).thenReturn("INV-202608-00042");

        Action action = mock(Action.class);
        when(action.getParameterValue(SetCounterValueActionExecuter.PARAM_COUNTER_NAME)).thenReturn("invoice");
        when(action.getParameterValue(SetCounterValueActionExecuter.PARAM_TARGET_PROP)).thenReturn("cm:description");

        executer.executeImpl(action, node);

        QName expectedProp = QName.createQName(CM_URI, "description");
        verify(counterService).getNextFormattedValue("invoice");
        verify(nodeService).setProperty(node, expectedProp, "INV-202608-00042");
    }

    @Test
    public void testAddParameterDefinitions_declaresBothParamsAsMandatoryText() {
        List<ParameterDefinition> params = new ArrayList<>();

        executer.addParameterDefinitions(params);

        assertEquals(2, params.size());
        ParameterDefinition counterName = params.get(0);
        ParameterDefinition targetProp = params.get(1);

        assertEquals(SetCounterValueActionExecuter.PARAM_COUNTER_NAME, counterName.getName());
        assertEquals(DataTypeDefinition.TEXT, counterName.getType());
        assertTrue("counter-name must be mandatory", counterName.isMandatory());

        assertEquals(SetCounterValueActionExecuter.PARAM_TARGET_PROP, targetProp.getName());
        assertEquals(DataTypeDefinition.TEXT, targetProp.getType());
        assertTrue("target-property must be mandatory", targetProp.isMandatory());
    }
}
