package com.airbnb.deeplinkdispatch

import androidx.annotation.VisibleForTesting
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Matches a [DeepLinkUri] against a list of [BaseRegistry]s, either one after another on the
 * calling thread or, if an [executor] is given, split into chunks that are matched concurrently.
 *
 * The result always lists the matches in registry order, so callers see the same order whether or
 * not the matching ran in parallel.
 *
 * Chunks are claimed from a shared counter by whichever thread gets there first, and the calling
 * thread claims chunks too. The caller therefore only ever waits for chunks another thread is
 * already working on, never for a task still sitting in the executor's queue. That keeps the
 * caller from deadlocking when the executor is busy or is the same pool the caller runs on.
 */
internal class ParallelRegistryMatcher
    @VisibleForTesting
    internal constructor(
        private val registries: List<BaseRegistry>,
        private val executor: Executor?,
        private val maxChunks: Int,
        private val minRegistriesPerChunk: Int,
    ) {
        constructor(registries: List<BaseRegistry>, executor: Executor?) : this(
            registries = registries,
            executor = executor,
            maxChunks = Runtime.getRuntime().availableProcessors(),
            minRegistriesPerChunk = MIN_REGISTRIES_PER_CHUNK,
        )

        private val chunks: List<List<BaseRegistry>> =
            if (executor == null) {
                listOf(registries)
            } else {
                val chunkCount = (registries.size / minRegistriesPerChunk).coerceIn(1, maxChunks.coerceAtLeast(1))
                val chunkSize = (registries.size + chunkCount - 1) / chunkCount
                if (chunkSize == 0) listOf(registries) else registries.chunked(chunkSize)
            }

        /** Number of chunks the registries are split into. 1 means matching runs on the calling thread only. */
        @VisibleForTesting
        internal val chunkCount: Int get() = chunks.size

        fun matchAll(
            uri: DeepLinkUri,
            pathSegmentReplacements: Map<ByteArray, ByteArray>,
        ): List<DeepLinkMatchResult> {
            if (executor == null || chunks.size == 1) {
                return registries.mapNotNull { it.idxMatch(uri, pathSegmentReplacements) }
            }

            val chunkResults = arrayOfNulls<List<DeepLinkMatchResult>>(chunks.size)
            val nextChunk = AtomicInteger(0)
            val chunksDone = CountDownLatch(chunks.size)
            val failure = AtomicReference<Throwable?>(null)

            // Claims and matches chunks until none are left. Run by the helper tasks and by the caller.
            val work =
                Runnable {
                    while (true) {
                        val index = nextChunk.getAndIncrement()
                        if (index >= chunks.size) return@Runnable
                        try {
                            chunkResults[index] = chunks[index].mapNotNull { it.idxMatch(uri, pathSegmentReplacements) }
                        } catch (t: Throwable) {
                            failure.compareAndSet(null, t)
                        } finally {
                            chunksDone.countDown()
                        }
                    }
                }

            // The caller works too, so one helper fewer than there are chunks is enough.
            repeat(chunks.size - 1) {
                try {
                    executor.execute(work)
                } catch (e: RejectedExecutionException) {
                    // The caller picks up any chunk no helper claims.
                }
            }
            work.run()
            // Only waits for chunks that a helper has claimed and is matching right now.
            chunksDone.await()

            failure.get()?.let { throw it }
            // The latch makes the helpers' writes to chunkResults visible here.
            return chunkResults.flatMap { it!! }
        }

        companion object {
            /**
             * Matching one registry takes very little time, so a chunk has to hold enough
             * registries to be worth handing to another thread.
             */
            const val MIN_REGISTRIES_PER_CHUNK = 16

            private const val SHARED_POOL_KEEP_ALIVE_SECONDS = 60L

            /**
             * Executor [BaseDeepLinkDelegate] uses when the app doesn't pass its own. It hands tasks to
             * one pool shared by every delegate in the process. The pool is only created the first
             * time a delegate has enough registries to match in parallel, and its threads exit after
             * a minute without work, so apps with few registries never start a thread.
             */
            val DEFAULT_EXECUTOR: Executor = Executor { command -> sharedPool.execute(command) }

            // The caller matches a chunk itself, so one thread per remaining core is enough.
            private val sharedPool: ThreadPoolExecutor by lazy {
                val threads = (Runtime.getRuntime().availableProcessors() - 1).coerceAtLeast(1)
                ThreadPoolExecutor(
                    threads,
                    threads,
                    SHARED_POOL_KEEP_ALIVE_SECONDS,
                    TimeUnit.SECONDS,
                    LinkedBlockingQueue(),
                    MatchThreadFactory(),
                ).apply { allowCoreThreadTimeOut(true) }
            }
        }

        private class MatchThreadFactory : ThreadFactory {
            private val count = AtomicInteger(0)

            override fun newThread(runnable: Runnable): Thread =
                Thread(runnable, "DeepLinkDispatch-match-${count.incrementAndGet()}").apply { isDaemon = true }
        }
    }
