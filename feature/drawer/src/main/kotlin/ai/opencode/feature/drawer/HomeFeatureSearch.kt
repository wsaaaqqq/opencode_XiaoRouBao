package ai.opencode.feature.drawer

import ai.opencode.server.model.OpenCodeModelRef
import ai.opencode.server.model.OpenCodeProject
import ai.opencode.server.model.OpenCodeSession
import ai.opencode.server.model.OpenCodeTranscriptItem
import java.util.Locale

/*
 * The drawer's all-sessions filter, following oos's session filter: whitespace-separated terms
 * all have to match (AND), a term prefixed with `!` excludes matches, and every term matches
 * case-insensitively as a substring of the session's metadata or messages.
 */

private val DrawerSearchWhitespace = Regex("[\\s\\u00A0\\u3000]+")

/** The parsed terms of the drawer's filter field. */
internal data class DrawerSearchFilter(
    val include: List<String>,
    val exclude: List<String>,
) {
    val isEmpty: Boolean get() = include.isEmpty() && exclude.isEmpty()

    fun matches(haystack: String): Boolean {
        for (term in include) if (!haystack.contains(term)) return false
        for (term in exclude) if (haystack.contains(term)) return false
        return true
    }
}

internal fun parseDrawerSearch(text: String): DrawerSearchFilter {
    val include = mutableListOf<String>()
    val exclude = mutableListOf<String>()
    for (part in text.trim().split(DrawerSearchWhitespace)) {
        if (part.isEmpty()) continue
        val excluded = when {
            part.startsWith("!") && part.length > 1 -> part.substring(1)
            // Chinese keyboards often enter the full-width exclamation mark.
            part.startsWith("！") && part.length > 1 -> part.substring(1)
            else -> null
        }
        if (excluded != null) {
            exclude += excluded.lowercase(Locale.ROOT)
        } else {
            include += part.lowercase(Locale.ROOT)
        }
    }
    return DrawerSearchFilter(include, exclude)
}

/** The session's searchable metadata and cached message texts, lowercased and newline-separated. */
internal fun drawerSearchHaystack(
    session: OpenCodeSession,
    project: OpenCodeProject?,
    localFirstPrompt: String?,
    items: List<OpenCodeTranscriptItem>?,
): String {
    val text = StringBuilder(160)
    fun add(value: String?) {
        if (!value.isNullOrEmpty()) text.append(value).append('\n')
    }
    add(session.id)
    add(session.title)
    add(session.directory)
    add(project?.name)
    add(project?.repository)
    add(project?.directory)
    session.model?.let { add(modelSearchText(it)) }
    add(session.agent)
    add(session.firstPrompt)
    if (localFirstPrompt != session.firstPrompt) add(localFirstPrompt)
    if (items != null) {
        for (item in items) {
            when (item) {
                is OpenCodeTranscriptItem.UserText -> add(item.text)
                is OpenCodeTranscriptItem.AssistantMarkdown -> add(item.text)
                else -> Unit
            }
        }
    }
    return text.toString().lowercase(Locale.ROOT)
}

/** oos's `parseModelID`: `provider/id#variant`, with a redundant provider left out. */
private fun modelSearchText(model: OpenCodeModelRef): String {
    val base = if (model.providerID.isNotEmpty() && !model.providerID.equals(model.id, ignoreCase = true)) {
        "${model.providerID}/${model.id}"
    } else {
        model.id
    }
    return if (model.variant.isNullOrEmpty()) base else "$base#${model.variant}"
}

/** Whether [session] matches the drawer's current filter; blank input matches everything. */
internal fun HomeFeature.State.matchesDrawerSearch(session: OpenCodeSession): Boolean {
    if (search.isBlank()) return true
    val filter = parseDrawerSearch(search)
    if (filter.isEmpty) return true
    val project = projects.firstOrNull { it.id == session.projectID }
    val local = sessions.firstOrNull { it.id == session.id }
    return filter.matches(
        drawerSearchHaystack(
            session = session,
            project = project,
            localFirstPrompt = local?.firstPrompt,
            items = transcriptCache[session.id],
        ),
    )
}
