package com.campus.stationery.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.*;

@JsonTest
@Import(JsonConfig.class)
class JsonContractTest {
    @Autowired ObjectMapper mapper;
    record Input(int quantity) {}

    @Test void unknownFieldsAreRejected() {
        assertThrows(UnrecognizedPropertyException.class,
                () -> mapper.readValue("{\"quantity\":2,\"role\":\"ADMIN\"}", Input.class));
    }
    @Test void fractionalQuantityIsRejected() {
        assertThrows(com.fasterxml.jackson.databind.JsonMappingException.class,
                () -> mapper.readValue("{\"quantity\":2.5}", Input.class));
    }
    @Test void stringQuantityIsRejected() {
        assertThrows(com.fasterxml.jackson.databind.JsonMappingException.class,
                () -> mapper.readValue("{\"quantity\":\"2\"}", Input.class));
    }
}
