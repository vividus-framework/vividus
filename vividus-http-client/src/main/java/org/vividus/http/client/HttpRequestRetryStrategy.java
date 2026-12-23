/*
 * Copyright 2019-2023 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.vividus.http.client;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.hc.client5.http.impl.DefaultRequestRetryStrategy;
import org.apache.hc.core5.http.HttpRequest;
import org.apache.hc.core5.http.HttpResponse;
import org.apache.hc.core5.util.TimeValue;

/**
 * Retry strategy using configured response codes and additional idempotent methods.
 */
public class HttpRequestRetryStrategy extends DefaultRequestRetryStrategy
{
    private final Set<Integer> statusCodes;
    private List<String> idempotentMethodsSendingRequestBody;

    /**
     * Creates a retry strategy.
     * @param maxRetries the maximum number of retries
     * @param retryInterval the default interval between response retries
     * @param statusCodes response status codes to retry, or null for none
     */
    public HttpRequestRetryStrategy(int maxRetries, Duration retryInterval, Set<Integer> statusCodes)
    {
        super(maxRetries, TimeValue.ZERO_MILLISECONDS, TimeValue.of(retryInterval));
        this.statusCodes = Set.copyOf(Optional.ofNullable(statusCodes).orElseGet(Set::of));
    }

    @Override
    protected boolean isIdempotent(final HttpRequest request)
    {
        boolean idempotent = super.isIdempotent(request);
        if (idempotent || idempotentMethodsSendingRequestBody == null)
        {
            return idempotent;
        }
        String method = request.getMethod().toUpperCase();
        return idempotentMethodsSendingRequestBody.contains(method);
    }

    @Override
    protected boolean isRetriable(Exception exception)
    {
        return true;
    }

    @Override
    protected boolean isRecoverable(HttpResponse response)
    {
        return statusCodes.contains(response.getCode());
    }

    public void setIdempotentMethodsSendingRequestBody(List<String> idempotentMethodsSendingRequestBody)
    {
        this.idempotentMethodsSendingRequestBody = idempotentMethodsSendingRequestBody;
    }
}
