package com.asama.network.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.List;

/**
 * WHY: embeddings and tag lists are stored as JSON text in plain PostgreSQL columns.
 * That removes the pgvector dependency; cosine similarity is computed in Java instead.
 * Trade-off (covered in README): this is a full scan, fine for thousands of agents,
 * and pgvector HNSW is the scale-up path.
 */
public final class JsonConverters {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonConverters() {}

    @Converter
    public static class DoubleArrayConverter implements AttributeConverter<double[], String> {
        @Override
        public String convertToDatabaseColumn(double[] attribute) {
            try {
                return attribute == null ? null : MAPPER.writeValueAsString(attribute);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Cannot serialize embedding", e);
            }
        }

        @Override
        public double[] convertToEntityAttribute(String dbData) {
            try {
                return dbData == null ? null : MAPPER.readValue(dbData, double[].class);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Cannot parse embedding", e);
            }
        }
    }

    @Converter
    public static class StringListConverter implements AttributeConverter<List<String>, String> {
        @Override
        public String convertToDatabaseColumn(List<String> attribute) {
            try {
                return MAPPER.writeValueAsString(attribute == null ? List.of() : attribute);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Cannot serialize tags", e);
            }
        }

        @Override
        public List<String> convertToEntityAttribute(String dbData) {
            try {
                return dbData == null ? List.of() : MAPPER.readValue(dbData, new TypeReference<>() {});
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Cannot parse tags", e);
            }
        }
    }
}
