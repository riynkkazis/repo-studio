package app.riynkk.repostudio.data

object DiffUtils {
    fun computeCompactDiff(oldText: String, newText: String, maxLines: Int = 24): List<DiffLine> {
        val oldLines = oldText.split('\n')
        val newLines = newText.split('\n')
        val result = mutableListOf<DiffLine>()

        val maxLen = maxOf(oldLines.size, newLines.size)
        for (i in 0 until maxLen) {
            val oldLine = oldLines.getOrNull(i)
            val newLine = newLines.getOrNull(i)
            if (oldLine == newLine) continue

            if (oldLine != null) {
                result.add(DiffLine(DiffType.REMOVED, oldLine, i + 1))
            }
            if (newLine != null) {
                result.add(DiffLine(DiffType.ADDED, newLine, i + 1))
            }
            if (result.size >= maxLines) break
        }
        return result
    }
}
