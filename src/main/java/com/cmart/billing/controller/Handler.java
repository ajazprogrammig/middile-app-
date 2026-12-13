package com.cmart.billing.controller;

import com.cmart.billing.service.RequestGateService;
import com.cmart.billing.service.RouteDispatchHelper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static com.cmart.billing.util.Common.printLog;

@Controller
@CrossOrigin(origins = "*")
public class Handler {

    private final RequestGateService requestGateService;
    private final RouteDispatchHelper routeDispatchHelper;
    private final JsonMapper jsonMapper = new JsonMapper();

    public Handler(RequestGateService requestGateService,
                   RouteDispatchHelper routeDispatchHelper) {
        this.requestGateService = requestGateService;
        this.routeDispatchHelper = routeDispatchHelper;
    }

    @RequestMapping("/**")
    public Object handle(HttpServletRequest request,
                         HttpServletResponse response,
                         HttpSession session) throws Exception {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        String rawBody = new String(StreamUtils.copyToByteArray(request.getInputStream()), StandardCharsets.UTF_8);
        String createdByHeader = request.getHeader("X-Created-By");

        printLog("##Start | method=" + method + " | uri=" + uri + " | createdBy=" + createdByHeader);

        RequestGateService.GateDecision gate = requestGateService.enforceIncoming(
                request, response, session, method, uri, rawBody, createdByHeader
        );
        if (gate.handled()) {
            if (gate.viewOrRedirect() != null) {
                requestGateService.recordAndValidateOutgoingResponse(
                        request, response, session, method, uri, gate.viewOrRedirect(), createdByHeader
                );
                return gate.viewOrRedirect();
            }
            writeJson(response, gate.statusCode(), gate.responseBody());
            requestGateService.recordAndValidateOutgoingResponse(
                    request, response, session, method, uri, gate.responseBody(), createdByHeader
            );
            return null;
        }

        if ("GET".equalsIgnoreCase(method)) {
            String page = routeDispatchHelper.resolvePageRoute(uri, request, session);
            if (page != null) return page;
        }

        if ("POST".equalsIgnoreCase(method) && ApiRoutes.API_AUTH_LOGIN.equals(uri)) {
            return routeDispatchHelper.handleAuthLogin(request, response, session, method, uri, rawBody, createdByHeader, this::writeJson);
        }
        if ("POST".equalsIgnoreCase(method) && ApiRoutes.API_AUTH_LOGOUT.equals(uri)) {
            return routeDispatchHelper.handleAuthLogout(request, response, session, method, uri, rawBody, createdByHeader, this::writeJson);
        }
        if ("GET".equalsIgnoreCase(method) && ApiRoutes.API_AUTH_SESSION.equals(uri)) {
            return routeDispatchHelper.handleSessionCheck(request, response, session, method, uri, createdByHeader, this::writeJson);
        }

        Object apiResult = routeDispatchHelper.dispatchApiRoutes(
                request, response, session, method, uri, rawBody, createdByHeader, this::writeJson
        );
        if (apiResult != null || response.isCommitted()) {
            return null;
        }

        if ("GET".equalsIgnoreCase(method) && routeDispatchHelper.isStaticAssetUri(uri)) {
            routeDispatchHelper.serveStaticResource(uri, response);
            return null;
        }

        writeJson(response, 404, Map.of("error", "Not found: " + uri));
        return null;
    }

    private void writeJson(HttpServletResponse response, int statusCode, Object body) throws IOException {
        response.setStatus(statusCode);
        if (statusCode == 204 || body == null) return;
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}