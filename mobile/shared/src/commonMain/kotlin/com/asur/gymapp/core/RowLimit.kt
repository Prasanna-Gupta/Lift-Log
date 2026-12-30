package com.asur.gymapp.core

/**
 * The most rows Supabase returns for one request (its default API setting).
 * It drops the rest without an error, so a full response may be missing some.
 */
internal const val MAX_ROWS_PER_REQUEST = 1000

/**
 * Every row of a query, one page at a time. [fetchPage] must sort by something
 * unique, or a row can be repeated or missed between pages.
 */
internal suspend fun <T> fetchAllPages(fetchPage: suspend (LongRange) -> List<T>): List<T> = buildList {
    do {
        val from = size.toLong()
        val page = fetchPage(from until from + MAX_ROWS_PER_REQUEST)
        addAll(page)
    } while (page.size >= MAX_ROWS_PER_REQUEST)
}

/**
 * Every row belonging to [ids], asking for [batchSize] ids at a time. When a
 * response is full, that batch is asked for again in halves until each part
 * fits. Rows keep the order the database gave them.
 */
internal suspend fun <T> fetchAllForIds(
    ids: List<String>,
    batchSize: Int,
    fetch: suspend (List<String>) -> List<T>,
): List<T> = ids.chunked(batchSize).flatMap { batch ->
    val rows = fetch(batch)
    if (rows.size < MAX_ROWS_PER_REQUEST || batch.size == 1) rows
    else fetchAllForIds(batch, (batch.size + 1) / 2, fetch)
}
