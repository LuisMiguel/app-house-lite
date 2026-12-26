package com.apphouse.mailfilters.support;

import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Procesador de ejemplo idempotente para pruebas de integración de HIST-023. Contabiliza
 * invocaciones y efectos laterales por pareja {@code (filterId, messageId)}; un nuevo
 * procesamiento del mismo par no repite el efecto. Permite programar resultados de éxito, fallo,
 * excepción y bloqueo para probar reintentos, aislamiento y concurrencia de forma determinista.
 */
public class IdempotentExampleProcessor implements MailProcessor {

    public static final String CODE = "EXAMPLE_IDEMPOTENT";

    private final ConcurrentHashMap<String, AtomicInteger> calls = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicInteger> sideEffects = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<ProcessingResult>> results =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<RuntimeException>> exceptions =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Block> blocks = new ConcurrentHashMap<>();
    private final List<MailProcessingContext> contexts =
            Collections.synchronizedList(new ArrayList<>());

    @Override
    public String getCode() {
        return CODE;
    }

    @Override
    public ProcessingResult process(MailProcessingContext context) {
        String key = key(context.filter().id(), context.message().id());
        calls.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        contexts.add(context);

        Block block = blocks.remove(key);
        if (block != null) {
            block.entered().countDown();
            try {
                if (!block.releaseLatch().await(15, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Blocked processor timed out");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Blocked processor interrupted", ex);
            }
        }

        ConcurrentLinkedQueue<RuntimeException> pendingExceptions = exceptions.get(key);
        if (pendingExceptions != null) {
            RuntimeException exception = pendingExceptions.poll();
            if (exception != null) {
                throw exception;
            }
        }

        ConcurrentLinkedQueue<ProcessingResult> pendingResults = results.get(key);
        ProcessingResult result = pendingResults == null ? null : pendingResults.poll();
        if (result == null) {
            result = ProcessingResult.success();
        }
        if (result.isSuccess()) {
            sideEffects.computeIfAbsent(key, ignored -> new AtomicInteger(1));
        }
        return result;
    }

    public void reset() {
        blocks.values().forEach(Block::release);
        blocks.clear();
        calls.clear();
        sideEffects.clear();
        results.clear();
        exceptions.clear();
        contexts.clear();
    }

    public Block blockNext(Long filterId, Long messageId) {
        Block block = new Block(new CountDownLatch(1), new CountDownLatch(1));
        blocks.put(key(filterId, messageId), block);
        return block;
    }

    public void failTimes(Long filterId, Long messageId, int times, String reason) {
        ConcurrentLinkedQueue<ProcessingResult> queue =
                results.computeIfAbsent(key(filterId, messageId), ignored -> new ConcurrentLinkedQueue<>());
        for (int i = 0; i < times; i++) {
            queue.add(ProcessingResult.failure(reason));
        }
    }

    public void enqueueResult(Long filterId, Long messageId, ProcessingResult result) {
        results.computeIfAbsent(key(filterId, messageId), ignored -> new ConcurrentLinkedQueue<>())
                .add(result);
    }

    public void enqueueException(Long filterId, Long messageId, RuntimeException exception) {
        exceptions.computeIfAbsent(key(filterId, messageId), ignored -> new ConcurrentLinkedQueue<>())
                .add(exception);
    }

    public int calls(Long filterId, Long messageId) {
        return count(calls, key(filterId, messageId));
    }

    public int sideEffects(Long filterId, Long messageId) {
        return count(sideEffects, key(filterId, messageId));
    }

    public List<MailProcessingContext> contextsFor(Long filterId, Long messageId) {
        String key = key(filterId, messageId);
        synchronized (contexts) {
            return contexts.stream()
                    .filter(context -> key.equals(key(context.filter().id(), context.message().id())))
                    .toList();
        }
    }

    private static int count(ConcurrentHashMap<String, AtomicInteger> counters, String key) {
        AtomicInteger counter = counters.get(key);
        return counter == null ? 0 : counter.get();
    }

    private static String key(Long filterId, Long messageId) {
        return filterId + ":" + messageId;
    }

    public record Block(CountDownLatch entered, CountDownLatch releaseLatch) {

        public boolean awaitEntered(long timeout, TimeUnit unit) throws InterruptedException {
            return entered.await(timeout, unit);
        }

        public void release() {
            releaseLatch.countDown();
        }
    }
}
