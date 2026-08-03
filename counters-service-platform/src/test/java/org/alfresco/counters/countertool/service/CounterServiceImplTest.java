package org.alfresco.counters.countertool.service;

import org.alfresco.counters.countertool.model.CounterDefinition;
import org.alfresco.counters.countertool.model.CounterModel;
import org.alfresco.repo.lock.JobLockService;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CounterServiceImplTest {

    private NodeService nodeService;
    private RetryingTransactionHelper txHelper;
    private JobLockService jobLockService;
    private CounterServiceImpl service;

    private final NodeRef storeRef = new NodeRef("workspace://SpacesStore/counter-store");

    @Before
    public void setUp() throws Exception {
        nodeService = mock(NodeService.class);
        txHelper = mock(RetryingTransactionHelper.class);
        jobLockService = mock(JobLockService.class);

        service = new CounterServiceImpl();
        service.setNodeService(nodeService);
        service.setRetryingTransactionHelper(txHelper);
        service.setJobLockService(jobLockService);

        // Run transaction callbacks inline so we can unit test the enclosed logic.
        when(txHelper.doInTransaction(any(RetryingTransactionCallback.class), anyBoolean(), anyBoolean()))
            .thenAnswer(inv -> ((RetryingTransactionCallback<?>) inv.getArgument(0)).execute());

        // Pre-seed the resolved Counter Store so the service skips lazy Data Dictionary lookup.
        setCounterStoreRef(service, storeRef);
    }

    private static void setCounterStoreRef(CounterServiceImpl svc, NodeRef ref) throws Exception {
        Field f = CounterServiceImpl.class.getDeclaredField("counterStoreRef");
        f.setAccessible(true);
        f.set(svc, ref);
    }

    /** Registers a single counter node under the store with the given properties. */
    private NodeRef stubCounterNode(String name, long current, int increment, String template, int padding) {
        NodeRef node = new NodeRef("workspace://SpacesStore/counter-" + name);
        ChildAssociationRef assoc = mock(ChildAssociationRef.class);
        when(assoc.getChildRef()).thenReturn(node);
        when(nodeService.getChildAssocs(storeRef)).thenReturn(Collections.singletonList(assoc));
        when(nodeService.getProperty(node, CounterModel.PROP_COUNTER_NAME)).thenReturn(name);
        when(nodeService.getProperty(node, CounterModel.PROP_CURRENT_VALUE)).thenReturn(current);
        when(nodeService.getProperty(node, CounterModel.PROP_INCREMENT)).thenReturn(increment);
        when(nodeService.getProperty(node, CounterModel.PROP_FORMAT_TEMPLATE)).thenReturn(template);
        when(nodeService.getProperty(node, CounterModel.PROP_PADDING)).thenReturn(padding);
        return node;
    }

    @Test
    public void testGetNextFormattedValue_incrementsPadsAndFormats() {
        when(jobLockService.getLock(any(QName.class), anyLong())).thenReturn("lock-token");
        NodeRef node = stubCounterNode("invoice", 41L, 1, "INV-{value}", 5);

        String result = service.getNextFormattedValue("invoice");

        assertEquals("INV-00042", result);
        verify(nodeService).setProperty(node, CounterModel.PROP_CURRENT_VALUE, 42L);
    }

    @Test
    public void testGetNextFormattedValue_substitutesDateTokens() {
        when(jobLockService.getLock(any(QName.class), anyLong())).thenReturn("lock-token");
        stubCounterNode("po", 0L, 1, "PO-{YYYY}-{value}", 0);

        String result = service.getNextFormattedValue("po");

        assertEquals("PO-" + LocalDate.now().getYear() + "-1", result);
    }

    @Test
    public void testGetNextFormattedValue_acquiresAndReleasesLock() {
        when(jobLockService.getLock(any(QName.class), anyLong())).thenReturn("lock-token");
        stubCounterNode("invoice", 0L, 1, "{value}", 0);

        service.getNextFormattedValue("invoice");

        verify(jobLockService).getLock(any(QName.class), eq(CounterModel.LOCK_TTL_MS));
        verify(jobLockService).releaseLock(eq("lock-token"), any(QName.class));
    }

    @Test
    public void testGetNextFormattedValue_releasesLockWhenTransactionFails() {
        when(jobLockService.getLock(any(QName.class), anyLong())).thenReturn("lock-token");
        // No counter node registered -> findCounterNode throws inside the transaction.
        when(nodeService.getChildAssocs(storeRef)).thenReturn(Collections.emptyList());

        try {
            service.getNextFormattedValue("missing");
            fail("Expected CounterNotFoundException");
        } catch (CounterNotFoundException expected) {
            // expected
        }

        verify(jobLockService).releaseLock(eq("lock-token"), any(QName.class));
    }

    @Test(expected = CounterAlreadyExistsException.class)
    public void testCreateCounter_duplicateThrows() {
        stubCounterNode("invoice", 0L, 1, "{value}", 0);

        service.createCounter(makeDefinition("invoice"));
    }

    @Test
    public void testCreateCounter_createsNodeWhenAbsent() {
        when(nodeService.getChildAssocs(storeRef)).thenReturn(Collections.emptyList());

        service.createCounter(makeDefinition("contract"));

        verify(nodeService).createNode(eq(storeRef), any(), any(QName.class),
            eq(CounterModel.TYPE_COUNTER), any());
    }

    @Test
    public void testDeleteCounter_deletesNode() {
        NodeRef node = stubCounterNode("invoice", 5L, 1, "{value}", 0);

        service.deleteCounter("invoice");

        verify(nodeService).deleteNode(node);
    }

    @Test
    public void testListCounters_returnsCounterNames() {
        NodeRef a = new NodeRef("workspace://SpacesStore/a");
        NodeRef b = new NodeRef("workspace://SpacesStore/b");
        ChildAssociationRef assocA = mock(ChildAssociationRef.class);
        ChildAssociationRef assocB = mock(ChildAssociationRef.class);
        when(assocA.getChildRef()).thenReturn(a);
        when(assocB.getChildRef()).thenReturn(b);
        when(nodeService.getChildAssocs(storeRef)).thenReturn(Arrays.asList(assocA, assocB));
        when(nodeService.getProperty(a, CounterModel.PROP_COUNTER_NAME)).thenReturn("invoice");
        when(nodeService.getProperty(b, CounterModel.PROP_COUNTER_NAME)).thenReturn("po");

        List<String> names = service.listCounters();

        assertEquals(Arrays.asList("invoice", "po"), names);
        verify(nodeService, never()).createNode(any(), any(), any(), any(), any());
    }

    private static CounterDefinition makeDefinition(String name) {
        CounterDefinition def = new CounterDefinition();
        def.setName(name);
        def.setFormatTemplate("{value}");
        def.setIncrement(1);
        def.setPadding(0);
        def.setStartValue(0);
        return def;
    }
}
