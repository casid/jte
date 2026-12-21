package gg.jte.springframework.boot.autoconfigure;

import gg.jte.TemplateEngine;
import gg.jte.TemplateNotFoundException;
import gg.jte.output.Utf8ByteOutput;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.core.io.buffer.PooledDataBuffer;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.result.view.AbstractUrlBasedView;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

public class ReactiveJteView extends AbstractUrlBasedView {

    private final TemplateEngine templateEngine;

    public ReactiveJteView(TemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    @Override
    public boolean checkResourceExists(@NonNull Locale locale) {
        String url = templateName();
        try {
            templateEngine.prepareForRendering(url);
            return true;
        } catch (TemplateNotFoundException e) {
            if (logger.isDebugEnabled()) {
                logger.debug("jte template [" + url + "] not found", e);
            }
            return false;
        }
    }

    @Override
    @NonNull
    protected Mono<Void> renderInternal(@NonNull Map<String, Object> renderAttributes, MediaType contentType, ServerWebExchange exchange) {
        return exchange.getResponse().writeWith(Mono
                .fromCallable(() -> {
                    String url = templateName();
                    Utf8ByteOutput output = new Utf8ByteOutput();
                    templateEngine.render(url, renderAttributes, output);

                    DataBuffer dataBuffer = exchange.getResponse().bufferFactory().allocateBuffer(DefaultDataBufferFactory.DEFAULT_INITIAL_CAPACITY);
                    try {
                        output.writeTo(dataBuffer.asOutputStream());
                        return dataBuffer;
                    } catch (IOException ex) {
                        DataBufferUtils.release(dataBuffer);
                        String message = "Could not load jte template for URL [" + getUrl() + "]";
                        throw new IllegalStateException(message, ex);
                    } catch (Throwable ex) {
                        DataBufferUtils.release(dataBuffer);
                        throw ex;
                    }
                }).doOnDiscard(PooledDataBuffer.class, DataBufferUtils::release));
    }

    /**
     * Spring view names may start with a slash, for instance {@code return "/greeting"}.
     * jte template names are relative to the template root, so the leading slash is dropped.
     */
    private String templateName() {
        String url = this.getUrl();
        return url != null && url.startsWith("/") ? url.substring(1) : url;
    }
}
