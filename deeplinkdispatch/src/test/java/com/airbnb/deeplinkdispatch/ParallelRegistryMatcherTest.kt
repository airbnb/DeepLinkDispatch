package com.airbnb.deeplinkdispatch

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.After
import org.junit.Test
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger

@kotlin.ExperimentalUnsignedTypes
class ParallelRegistryMatcherTest {
    private val pool = Executors.newFixedThreadPool(4)

    @After
    fun tearDown() {
        pool.shutdownNow()
    }

    // 40 registries. Registry i handles airbnb://host/r<i> and every registry handles
    // airbnb://shared/{id}, so a "shared" URI matches in all of them.
    private val registries =
        (0 until 40).map { index ->
            testRegistry(
                listOf(
                    DeepLinkEntry.ActivityDeeplinkEntry("airbnb://host/r$index", "Registry$index"),
                    DeepLinkEntry.ActivityDeeplinkEntry("airbnb://shared/{id}", "Shared$index"),
                ),
            )
        }

    private fun matcher(
        executor: Executor?,
        maxChunks: Int = 4,
        minRegistriesPerChunk: Int = 4,
    ) = ParallelRegistryMatcher(registries, executor, maxChunks, minRegistriesPerChunk)

    private fun ParallelRegistryMatcher.classNames(uri: String) =
        matchAll(DeepLinkUri.parse(uri), emptyMap()).map {
            it.deeplinkEntry.className
        }

    @Test
    fun `parallel matching returns the same matches in registry order as sequential matching`() {
        val sequential = matcher(executor = null)
        val parallel = matcher(executor = pool)
        assertThat(parallel.chunkCount).isEqualTo(4)

        val expected = (0 until 40).map { "Shared$it" }
        assertThat(sequential.classNames("airbnb://shared/1")).isEqualTo(expected)
        repeat(50) {
            assertThat(parallel.classNames("airbnb://shared/1")).isEqualTo(expected)
        }
        assertThat(parallel.classNames("airbnb://host/r37")).containsExactly("Registry37")
        assertThat(parallel.classNames("airbnb://nothing/here")).isEmpty()
    }

    @Test
    fun `without an executor matching runs on the calling thread only`() {
        assertThat(matcher(executor = null).chunkCount).isEqualTo(1)
    }

    @Test
    fun `too few registries to fill two chunks are matched on the calling thread`() {
        val executor = CountingExecutor(pool)
        val matcher = matcher(executor = executor, minRegistriesPerChunk = 30)
        assertThat(matcher.chunkCount).isEqualTo(1)
        assertThat(matcher.classNames("airbnb://host/r5")).containsExactly("Registry5")
        assertThat(executor.executed.get()).isZero
    }

    @Test
    fun `the caller does all the work when the executor never runs its tasks`() {
        // An executor that accepts tasks but never runs them, like a saturated pool. If the caller
        // waited for queued tasks this test would hang.
        val dropping = Executor { }
        val matcher = matcher(executor = dropping)
        assertThat(matcher.classNames("airbnb://shared/1")).hasSize(40)
    }

    @Test
    fun `the caller does all the work when the executor rejects tasks`() {
        val rejecting = Executor { throw RejectedExecutionException("full") }
        assertThat(matcher(executor = rejecting).classNames("airbnb://host/r39")).containsExactly("Registry39")
    }

    @Test
    fun `a failure while matching on another thread is rethrown to the caller`() {
        val failingRegistries =
            registries.take(8) +
                object : BaseRegistry(ByteArray(1), emptyArray()) {} + // A truncated index makes matching throw.
                registries.drop(8)
        val matcher = ParallelRegistryMatcher(failingRegistries, pool, maxChunks = 4, minRegistriesPerChunk = 4)
        assertThatThrownBy { matcher.matchAll(DeepLinkUri.parse("airbnb://shared/1"), emptyMap()) }
            .isNotNull
    }

    @Test
    fun `delegate with an executor finds the same entry as without`() {
        val sequential = BaseDeepLinkDelegate(registries)
        val parallel = BaseDeepLinkDelegate(registries = registries, registryMatchExecutor = pool)
        listOf("airbnb://host/r0", "airbnb://host/r21", "airbnb://unknown").forEach { uri ->
            assertThat(parallel.findEntry(uri)?.deeplinkEntry).isEqualTo(sequential.findEntry(uri)?.deeplinkEntry)
        }
    }

    @Test
    fun `delegate matches in parallel by default and passing null keeps matching sequential`() {
        val default = BaseDeepLinkDelegate(registries)
        val sequential = BaseDeepLinkDelegate(registries = registries, registryMatchExecutor = null)
        listOf("airbnb://host/r0", "airbnb://host/r21", "airbnb://host/r39", "airbnb://unknown").forEach { uri ->
            assertThat(default.findEntry(uri)?.deeplinkEntry).isEqualTo(sequential.findEntry(uri)?.deeplinkEntry)
        }
        // 40 registries with at least 16 per chunk is enough for two chunks.
        assertThat(ParallelRegistryMatcher(registries, ParallelRegistryMatcher.DEFAULT_EXECUTOR).chunkCount).isGreaterThan(1)
        assertThat(ParallelRegistryMatcher(registries.take(20), ParallelRegistryMatcher.DEFAULT_EXECUTOR).chunkCount).isEqualTo(1)
    }

    @Test
    fun `the default executor runs tasks on daemon threads`() {
        val thread = java.util.concurrent.CompletableFuture<Thread>()
        ParallelRegistryMatcher.DEFAULT_EXECUTOR.execute { thread.complete(Thread.currentThread()) }
        val worker = thread.get(5, java.util.concurrent.TimeUnit.SECONDS)
        assertThat(worker.isDaemon).isTrue
        assertThat(worker.name).startsWith("DeepLinkDispatch-match-")
    }

    private class CountingExecutor(
        private val delegate: Executor,
    ) : Executor {
        val executed = AtomicInteger(0)

        override fun execute(command: Runnable) {
            executed.incrementAndGet()
            delegate.execute(command)
        }
    }
}
