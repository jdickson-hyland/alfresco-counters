package org.alfresco.counters.countertool.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CounterDefinitionTest {

    @Test
    public void testFromJson_parsesAllFields() {
        JSONObject json = new JSONObject(
            "{\"name\":\"invoice\",\"startValue\":10,\"increment\":2,\"padding\":5,\"formatTemplate\":\"INV-{value}\"}");

        CounterDefinition def = CounterDefinition.fromJson(json);

        assertEquals("invoice", def.getName());
        assertEquals(10L, def.getStartValue());
        assertEquals(2, def.getIncrement());
        assertEquals(5, def.getPadding());
        assertEquals("INV-{value}", def.getFormatTemplate());
    }

    @Test
    public void testFromJson_appliesDefaultsForMissingFields() {
        CounterDefinition def = CounterDefinition.fromJson(new JSONObject("{}"));

        assertNull(def.getName());
        assertEquals(0L, def.getStartValue());
        assertEquals(1, def.getIncrement());
        assertEquals(0, def.getPadding());
        assertEquals("{value}", def.getFormatTemplate());
    }

    @Test
    public void testToJson_serializesAllFields() {
        CounterDefinition def = new CounterDefinition();
        def.setName("po");
        def.setStartValue(100);
        def.setIncrement(5);
        def.setPadding(4);
        def.setFormatTemplate("PO-{YYYY}-{value}");

        JSONObject json = def.toJson();

        assertEquals("po", json.getString("name"));
        assertEquals(100L, json.getLong("startValue"));
        assertEquals(5, json.getInt("increment"));
        assertEquals(4, json.getInt("padding"));
        assertEquals("PO-{YYYY}-{value}", json.getString("formatTemplate"));
    }

    @Test
    public void testToJson_nullTemplateSerializedAsEmptyString() {
        CounterDefinition def = new CounterDefinition();
        def.setName("po");
        def.setFormatTemplate(null);

        assertEquals("", def.toJson().getString("formatTemplate"));
    }

    @Test
    public void testJsonRoundTrip_preservesValues() {
        CounterDefinition original = new CounterDefinition();
        original.setName("contract");
        original.setStartValue(42);
        original.setIncrement(3);
        original.setPadding(6);
        original.setFormatTemplate("C-{DD}{MM}-{value}");

        CounterDefinition restored = CounterDefinition.fromJson(original.toJson());

        assertEquals(original.getName(), restored.getName());
        assertEquals(original.getStartValue(), restored.getStartValue());
        assertEquals(original.getIncrement(), restored.getIncrement());
        assertEquals(original.getPadding(), restored.getPadding());
        assertEquals(original.getFormatTemplate(), restored.getFormatTemplate());
    }
}
