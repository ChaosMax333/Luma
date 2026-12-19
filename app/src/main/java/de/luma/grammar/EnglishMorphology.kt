package de.luma.grammar

/** Small closed inflection table for sentence slots and common learner errors.
 * A missing entry is never permission to invent a form by appending an s. */
internal object EnglishMorphology {
    data class Verb(val base: String,val third: String,val past: String,val participle: String)
    private val verbs = """
        have has had had
        do does did done
        go goes went gone
        eat eats ate eaten
        drink drinks drank drunk
        read reads read read
        write writes wrote written
        see sees saw seen
        buy buys bought bought
        wear wears wore worn
        speak speaks spoke spoken
        take takes took taken
        give gives gave given
        come comes came come
        get gets got got
        swim swims swam swum
        run runs ran run
        make makes made made
        teach teaches taught taught
        study studies studied studied
        watch watches watched watched
        like likes liked liked
        work works worked worked
        play plays played played
        live lives lived lived
        count counts counted counted
        want wants wanted wanted
        visit visits visited visited
        walk walks walked walked
        need needs needed needed
        drive drives drove driven
        know knows knew known
        help helps helped helped
        call calls called called
        love loves loved loved
        cook cooks cooked cooked
        arrive arrives arrived arrived
        wait waits waited waited
        agree agrees agreed agreed
    """.trimIndent().lines().map {
        val v = it.split(' ')
        Verb(v[0],v[1],v[2],v[3])
    }
    // A1 also carries inflections in its word blocks. Each slot is tied to a
    // topic and a block, so noun phrases and bare verbs never share a slot.
    private val bareMass = setOf("water","tea","coffee","milk","juice","bread","cheese","muesli","honey")
    private val barePlurals = mapOf(
        "egg" to "eggs","dog" to "dogs","cat" to "cats","bird" to "birds","duck" to "ducks",
        "fox" to "foxes","car" to "cars","bus" to "buses","bridge" to "bridges","house" to "houses",
        "train" to "trains","apple" to "apples","pear" to "pears","strawberry" to "strawberries",
        "banana" to "bananas","cherry" to "cherries","potato" to "potatoes","tomato" to "tomatoes",
        "onion" to "onions","carrot" to "carrots","cucumber" to "cucumbers","shoe" to "shoes",
        "sock" to "socks","hat" to "hats","dress" to "dresses","jacket" to "jackets","book" to "books",
        "newspaper" to "newspapers","magazine" to "magazines","novel" to "novels","comic" to "comics")
    fun bareObject(term: String) = term in bareMass || term in barePlurals.values

    private val byBase = verbs.associateBy { it.base }
    private val inflected = verbs.flatMap { v -> listOf(v.third,v.past,v.participle).map { it to v } }.toMap()
    private val singular = setOf("he","she","it") + Library.names.map { it.lowercase() }
    private val plural = setOf("i","you","we","they")
    private val modal = setOf("can","could","will","would","should","must","may","might","cannot")
    private val negative = setOf("don't","doesn't","didn't","can't","couldn't","won't","wouldn't","shouldn't","mustn't")
    private val tokens = Regex("[a-z]+(?:'[a-z]+)?")
    private val mass = setOf("water","rice","milk","bread","advice","information","furniture","homework","money","luggage","equipment")
    private val irregularPlural = mapOf("child" to "children","person" to "people","man" to "men",
        "woman" to "women","mouse" to "mice","foot" to "feet","tooth" to "teeth","goose" to "geese")
    private val count = setOf("two","three","four","five","many","several")
    private val units = setOf("book","cat","dog","apple","bus","box","city","ticket","student","friend","car","egg","orange")
    private val vowels = setOf("apple","egg","orange","hour","umbrella","interesting","old","airport","elephant",
        "ice","engineer","office","animal","eraser","ant","envelope","onion","apartment","aunt","address")
    private val consonants = setOf("coffee","tea","book","banana","car","ticket","university","restaurant","dog",
        "hotel","house","bike","sandwich","door","student","teacher","euro","uniform","child","cat","burger","pen","bowl")
    private val noArticle = (units.map { pluralOf(it) } + irregularPlural.values + listOf("jeans","trousers","shoes")).toSet()
    private fun pluralOf(s: String) = irregularPlural[s] ?: when (s) {
        "box","bus" -> s+"es"
        "city" -> "cities"
        else -> s+"s"
    }

    fun verbFits(subject: String, verb: String): Boolean {
        val v = byBase[verb] ?: inflected[verb] ?: return false
        return when (subject.lowercase()) {
            in singular -> v.third == verb
            in plural -> v.base == verb
            else -> false
        }
    }

    fun inspect(input: String): GrammarError? {
        val words = tokens.findAll(buildString(input.length) { input.forEach { append(it.lowercaseChar()) } }.replace('’','\'')).toList()
        fun w(i: Int) = words.getOrNull(i)?.value.orEmpty()
        fun fix(i: Int, replacement: String, rule: String, last: Int = i): GrammarError {
            val start = words[i].range.first
            val end = words[last].range.last+1
            val value = if (input[start].isUpperCase()) replacement.replaceFirstChar { it.uppercase() } else replacement
            return GrammarError(Category.GRAMMAR,start,end,input.replaceRange(start,end,value),
                Library.byId.getValue(rule).rule,rule)
        }
        for (i in words.indices) {
            val word = w(i)
            val noun = w(i+1)
            if (word in count && w(i-1) != "number" && (noun in irregularPlural || noun in units) && w(i+2) !in setOf("tickets","stops","drivers"))
                return fix(i+1,pluralOf(noun),"plural")
            if (word in setOf("a","an")) {
                if ((noun in mass || noun in noArticle) && (i+2 == words.size || w(i+2) in setOf("today","here","now","please")))
                    return fix(i,"some","countable")
                if (word == "a" && noun in vowels) return fix(i,"an","article")
                if (word == "an" && noun in consonants) return fix(i,"a","article")
            }
            if (word == "many" && noun in mass) return fix(i,"much","countable")
            if (word == "much" && noun in noArticle) return fix(i,"many","countable")
        }
        val start = if (w(0) in setOf("yesterday","today","often","usually","sometimes","tomorrow")) 1 else 0
        val question = w(start) in modal || w(start) in setOf("do","does","did")
        val subjectAt = if (question) start+1 else start
        val subject = w(subjectAt)
        val third = subject in singular
        if (!third && subject !in plural) return null
        val v = subjectAt+1
        val verb = w(v)
        val aux = if (question) w(start) else verb
        val auxAt = if (question) start else v
        val doForm = aux in setOf("does","do","did","doesn't","don't","didn't")
        if (doForm && aux != "did" && aux != "didn't" && third != aux.startsWith("does")) {
            val right = if (third) "does" else "do"
            return fix(auxAt,right + if (aux.endsWith("n't")) " not" else "","negative")
        }
        if (doForm || aux in modal || aux in negative) {
            val next = if (question) v else v+1
            val pos = if (w(next) == "not") next+1 else next
            val baseAt = if (w(pos) == "to") pos+1 else pos
            val form = w(baseAt)
            val action = byBase[form] ?: inflected[form]
            if (action != null && (baseAt != pos || action.base != form))
                return fix(pos,action.base,if (doForm) "negative" else "modal",baseAt)
            if (form in setOf("is","are","am","was","were","been") && !doForm) return fix(baseAt,"be","modal")
            return null
        }
        if (verb in setOf("am","is","are")) {
            val next = w(v+1)
            if (next in byBase && next !in setOf("like","read","work","help","play","cook","love","home"))
                return fix(v,if (third) byBase.getValue(next).third else next,"present",v+1)
        }
        if (verb in setOf("has","have","had")) {
            val action = inflected[w(v+1)] ?: byBase[w(v+1)]
            if (action != null && action.past == w(v+1) && action.participle != action.past)
                return fix(v+1,action.participle,"perfect")
        }
        val action = byBase[verb] ?: inflected[verb]
        if (action != null && verb in setOf(action.base,action.third)) {
            if ((w(0) == "yesterday" || w(words.lastIndex) == "yesterday") && action.past != verb)
                return fix(v,action.past,"past")
            if (third && verb == action.base && action.base != action.past) return fix(v,action.third,"present")
            if (!third && verb == action.third) return fix(v,action.base,"present")
        }
        return null
    }
}
