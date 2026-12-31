package com.jeiel.daddygifttracker.domain

/** 이름 찾기. 가운데 글자부터 쳐도 되고, 초성만 쳐도 되고, 마지막 글자를 치는 도중이어도 찾는다. */
object NameSearch {
    private const val INITIALS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"

    fun matches(query: String, target: String): Boolean {
        val q = query.filterNot { it.isWhitespace() }.lowercase()
        if (q.isEmpty()) return true
        val t = target.filterNot { it.isWhitespace() }.lowercase()
        return (0..t.length - q.length).any { start ->
            q.indices.all { i -> same(q[i], t[start + i], last = i == q.lastIndex) }
        }
    }

    private fun same(q: Char, t: Char, last: Boolean): Boolean {
        if (q == t) return true
        if (t !in '가'..'힣') return false
        val index = t - '가'
        if (q in INITIALS) return INITIALS[index / 588] == q
        // '기'까지 친 상태에서 '김'을 찾는다. 받침이 없는 글자일 때만.
        return last && q in '가'..'힣' && (q - '가') % 28 == 0 && (q - '가') / 28 == index / 28
    }
}
