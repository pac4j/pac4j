package org.pac4j.test.web;

import fi.iki.elonen.NanoHTTPD;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A server response.
 *
 * @author Jerome Leleu
 * @since 2.1.0
 */
@Getter
@RequiredArgsConstructor
public class ServerResponse {

    private final NanoHTTPD.Response.IStatus status;

    private final String mimeType;

    private final String body;
}
