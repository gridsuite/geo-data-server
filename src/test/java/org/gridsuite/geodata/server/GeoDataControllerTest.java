/**
 * Copyright (c) 2019, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.gridsuite.geodata.server;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.powsybl.iidm.network.Country;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.VariantManagerConstants;
import com.powsybl.iidm.network.test.EurostagTutorialExample1Factory;
import com.powsybl.network.store.client.NetworkStoreService;
import com.powsybl.network.store.client.PreloadingStrategy;
import com.powsybl.network.store.client.ResourceAttributesRestClientImpl;
import com.powsybl.ws.commons.error.BaseExceptionHandler;
import org.gridsuite.geodata.server.error.GeoDataExceptionHandler;
import org.gridsuite.geodata.server.repositories.LineRepository;
import org.gridsuite.geodata.server.repositories.SubstationRepository;
import org.hamcrest.core.StringContains;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

import static com.powsybl.network.store.model.NetworkStoreApi.VERSION;
import static org.hamcrest.collection.IsCollectionWithSize.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * @author Chamseddine Benhamed <chamseddine.benhamed at rte-france.com>
 */
@WebMvcTest(GeoDataController.class)
@Import({BaseExceptionHandler.class, GeoDataExceptionHandler.class, PropertyServerNameProvider.class})
class GeoDataControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NetworkStoreService service;

    @MockitoBean
    private SubstationRepository substationRepository;

    @MockitoBean
    private LineRepository lineRepository;

    @MockitoBean
    private GeoDataObserver geoDataObserver;

    @MockitoBean
    private ResourceAttributesRestClientImpl restClient;

    private static final String VARIANT_ID = "First_variant";
    private static final String WRONG_VARIANT_ID = "Wrong_variant";

    @Test
    void test() throws Exception {
        UUID networkUuid = UUID.fromString("7928181c-7977-4592-ba19-88027e4254e4");

        Network testNetwork = EurostagTutorialExample1Factory.create();
        testNetwork.getVariantManager().cloneVariant(VariantManagerConstants.INITIAL_VARIANT_ID, VARIANT_ID);
        given(service.getNetwork(networkUuid)).willReturn(testNetwork);
        given(service.getNetwork(networkUuid, PreloadingStrategy.NONE)).willReturn(testNetwork);
        given(service.getNetwork(networkUuid, PreloadingStrategy.COLLECTION)).willReturn(testNetwork);

        // Just to hold the async state that we need to pass immediately back to mockmvc
        // as per https://docs.spring.io/spring-framework/reference/testing/mockmvc/hamcrest/async-requests.html
        // to mimic servlet 3.0+ AsyncContext not done automatically by TestDispatcherServlet (unlike the real servlet
        // container in production)
        // Note: if the controller throws before returning the completablefuture, the request is not async and we don't
        // need this and we must not call asyncStarted() and asyncDispatch()
        ResultActions mockMvcResultActions;

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid)
                .contentType(APPLICATION_JSON))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID)
                .contentType(APPLICATION_JSON))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid + "&variantId=" + WRONG_VARIANT_ID)
                .contentType(APPLICATION_JSON))
                .andExpect(content().string(StringContains.containsString("Variant '" + WRONG_VARIANT_ID + "' not found")))
                .andExpect(status().isNotFound());

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid)
                .contentType(APPLICATION_JSON))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID)
                .contentType(APPLICATION_JSON))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid + "&variantId=" + WRONG_VARIANT_ID)
                .contentType(APPLICATION_JSON))
                .andExpect(content().string(StringContains.containsString("Variant '" + WRONG_VARIANT_ID + "' not found")))
                .andExpect(status().isNotFound());

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID + "&country=" + Country.FR)
                        .contentType(APPLICATION_JSON)
                        .content("[\"P1\", \"P2\"]"))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID)
                        .contentType(APPLICATION_JSON)
                        .content("[\"P1\", \"P2\"]"))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID + "&country=" + Country.FR)
                        .contentType(APPLICATION_JSON)
                        .content("[\"NHV1_NHV2_2\", \"NHV1_NHV2_1\"]"))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvcResultActions = mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid + "&variantId=" + VARIANT_ID)
                        .contentType(APPLICATION_JSON)
                        .content("[\"NHV1_NHV2_2\", \"NHV1_NHV2_1\"]"))
                .andExpect(request().asyncStarted());
        mvc.perform(asyncDispatch(mockMvcResultActions.andReturn()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void testGetLinesError() throws Exception {
        UUID networkUuid = UUID.fromString("7928181c-7977-4592-ba19-88027e4254e4");
        Network testNetwork = EurostagTutorialExample1Factory.create();
        given(service.getNetwork(networkUuid)).willReturn(testNetwork);
        given(service.getNetwork(networkUuid, PreloadingStrategy.COLLECTION)).willReturn(testNetwork);
        given(lineRepository.findAllById(any())).willThrow(new UncheckedIOException("Parsing error", new IOException("IO")));

        MvcResult mvcResult = mvc.perform(post("/" + VERSION + "/lines/infos?networkUuid=" + networkUuid)
            .contentType(APPLICATION_JSON))
                    .andExpect(request().asyncStarted())
                    .andReturn();
        mvc.perform(asyncDispatch(mvcResult))
            .andExpect(status().isInternalServerError());
    }

    @Test
    void testNetworkNotFound() throws Exception {
        UUID unknownNetworkUuid = UUID.fromString("00000000-0000-0000-0000-000000000000");
        given(service.getNetwork(unknownNetworkUuid, PreloadingStrategy.COLLECTION)).willReturn(null);

        String res = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + unknownNetworkUuid)
                        .contentType(APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertProblemDetailBody(res, "geoData.networkNotFound");
    }

    @Test
    void testInvalidCountry() throws Exception {
        UUID networkUuid = UUID.fromString("7928181c-7977-4592-ba19-88027e4254e4");

        String res = mvc.perform(post("/" + VERSION + "/substations/infos?networkUuid=" + networkUuid + "&country=NOT_A_COUNTRY")
                        .contentType(APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertProblemDetailBody(res, "geoData.invalidCountry");
    }

    private void assertProblemDetailBody(String responseBody, String expectedBusinessErrorCode) throws JsonProcessingException {
        JsonNode body = new ObjectMapper().readTree(responseBody);
        assertEquals(expectedBusinessErrorCode, body.get("businessErrorCode").asText());
        assertTrue(body.has("detail"));
        assertFalse(body.get("detail").asText().isBlank());
        assertTrue(body.has("server"));
        assertFalse(body.get("server").asText().isBlank());
        assertTrue(body.has("timestamp"));
    }
}
