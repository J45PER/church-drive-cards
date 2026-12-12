package com.churchdrive.app

import com.churchdrive.app.ui.RememberedAisle
import com.churchdrive.app.ui.isStepsTask
import com.churchdrive.app.ui.parseShoppingList
import com.churchdrive.app.ui.mapsWebUrl
import com.churchdrive.app.ui.navigationUri
import com.churchdrive.app.ui.ShoppingPlace
import com.churchdrive.app.ui.optionLabel
import com.churchdrive.app.ui.placeMapHtml
import com.churchdrive.app.ui.parsePlace
import com.churchdrive.app.ui.ShoppingOption
import com.churchdrive.app.ui.openLists
import com.churchdrive.app.ui.parseShopping
import com.churchdrive.app.ui.parseShoppingChoice
import com.churchdrive.app.ui.shoppingConfirm
import com.churchdrive.app.ui.shoppingIdFromLink
import com.churchdrive.app.ui.shoppingIdOf
import com.churchdrive.app.ui.shoppingNote
import com.churchdrive.app.ui.splitItems
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShoppingDataTest {
    private val reply = JSONObject(
        """{"mine":"Jamie","missed":[{"text":"Eggs"}],"people":["Hayley","Jamie"],
        "lists":[
          {"id":"aaaaaa111111","name":"Weekly","people":["Jamie","Hayley"],"date":"2026-10-14","time":"09:30","places":[{"name":"Lidl Protaras","address":"Protaras, Cyprus","lat":35.0123,"lon":34.0567}],"done":false,
           "items":[{"id":"i1","text":"Milk","status":"open"},{"id":"i2","text":"Bread","status":"bought"}]},
          {"id":"bbbbbb222222","name":"","people":["Hayley"],"date":"","places":[],"done":false,"items":[]},
          {"id":"cccccc333333","name":"Old","people":["Jamie"],"date":"2026-10-01","places":[],"done":true,"items":[]}]}""",
    )

    @Test
    fun readsTheListsAndWhatWasMissed() {
        val s = parseShopping(reply)!!
        assertEquals(3, s.lists.size)
        assertEquals(listOf("Eggs"), s.missed)
        assertEquals("Lidl Protaras", s.lists[0].places.single().name)
        assertEquals("09:30", s.lists[0].time)
        assertEquals("", s.lists[1].time)
        assertEquals(1, s.lists[0].open)
        assertEquals("Shopping", s.lists[1].title)
        assertNull(parseShopping(null))
        assertNull(parseShopping(JSONObject("{}")))
    }

    @Test
    fun readsTheMainListItemsSuggestionsAndWhoIsShopping() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"categories":["Fruit and veg","Dairy","Other"],
            "suggestions":[{"text":"Bread","cat":"Bakery","reason":"most weeks"}],
            "now":{"person":"Hayley","place":"Tesco Extra","left":3},
            "lists":[{"id":"aaaaaa111111","name":"Shopping","main":true,"people":["Jamie"],"date":"","places":[],"done":false,
              "items":[{"id":"i1","text":"Milk","status":"open","qty":2,"note":"semi-skimmed","cat":"Dairy"},{"id":"i2","text":"Eggs","status":"open"}]},
              {"id":"bbbbbb222222","name":"Costco run","people":["Jamie"],"date":"2026-11-29","places":[],"done":false,"items":[]}]}""",
        ))!!
        assertEquals("aaaaaa111111", s.main?.id)
        assertEquals(listOf("bbbbbb222222"), s.trips.map { it.id })
        assertEquals(listOf("Fruit and veg", "Dairy", "Other"), s.categories)
        val milk = s.main!!.items[0]
        assertEquals(Triple(2, "semi-skimmed", "Dairy"), Triple(milk.qty, milk.note, milk.cat))
        assertEquals("x2", milk.qtyLabel)
        assertEquals("", s.main!!.items[1].qtyLabel)
        assertEquals("Bread", s.suggestions.single().text)
        assertEquals("Hayley", s.now?.person)
        assertEquals(3, s.now?.left)
        assertNull(s.offer)
        // The main list is not a trip, so the shopping card leaves it out.
        assertEquals(listOf("bbbbbb222222"), openLists(s).map { it.id })
    }

    @Test
    fun readsTheAislesTheRememberedProductsAndWhetherThePackIsKnown() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"categories":["Garden","Dairy","Unsorted"],"aisles":["Garden","Dairy"],
            "remembered":[{"key":"heinz tomato ketchup","text":"Heinz Tomato Ketchup","cat":"Cupboard","ean":"5000157024671"},{"key":"","text":"x","cat":"y"}],
            "lists":[{"id":"aaaaaa111111","name":"Shopping","main":true,"people":["Jamie"],"places":[],"done":false,
              "items":[{"id":"i1","text":"Milk","status":"open","psize":"known"},{"id":"i2","text":"Crisps","status":"open","psize":"unsure"},{"id":"i3","text":"Bread","status":"open"}]}]}""",
        ))!!
        assertEquals(listOf("Garden", "Dairy"), s.aisles)
        assertEquals(listOf("Garden", "Dairy", "Unsorted"), s.categories)
        assertEquals(listOf(RememberedAisle("heinz tomato ketchup", "Heinz Tomato Ketchup", "Cupboard")), s.remembered)
        assertEquals(listOf("known", "unsure", ""), s.main!!.items.map { it.psize })
    }

    @Test
    fun readsCliveOfferOfTheWeeklyGroceryShop() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"lists":[],
            "offer":{"name":"Weekly grocery shop","date":"2026-11-28","time":"10:00","place":"Tesco Extra","day":"Saturday"}}""",
        ))!!
        assertEquals(listOf("Weekly grocery shop", "10:00", "Tesco Extra", "Saturday"), s.offer.let { listOf(it!!.name, it.time, it.place, it.day) })
    }

    @Test
    fun openListsAreSoonestFirstAndOnlyThePersons() {
        val s = parseShopping(reply)!!
        assertEquals(listOf("aaaaaa111111", "bbbbbb222222"), openLists(s).map { it.id })
        assertEquals(listOf("aaaaaa111111"), openLists(s, "Jamie").map { it.id })
    }

    @Test
    fun theShoppingCardNeverListsAStepsList() {
        val withSteps = JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"lists":[
              {"id":"aaaaaa111111","name":"Weekly","people":["Jamie"],"date":"","places":[],"done":false,"items":[{"id":"i1","text":"Milk","status":"open"}]},
              {"id":"dddddd444444","kind":"steps","name":"Ring","people":["Jamie"],"date":"","places":[],"done":false,"items":[{"id":"i2","text":"Step","status":"open"}]}]}""",
        )
        val s = parseShopping(withSteps)!!
        assertEquals(2, s.lists.size)
        assertEquals(listOf("aaaaaa111111"), openLists(s, "Jamie").map { it.id })
    }

    @Test
    fun aTaskPointsAtItsListThroughTheMarker() {
        val d = "• Milk\n• Eggs\nchurch-drive-shopping:aaaaaa111111"
        assertEquals("aaaaaa111111", shoppingIdOf(d))
        assertEquals("", shoppingIdOf("Mon 09:00 · for Hayley"))
        assertEquals("", shoppingIdOf(null))
        assertEquals("2 to get", shoppingNote(d))
    }

    @Test
    fun aReminderLinkOpensTheList() {
        assertEquals("aaaaaa111111", shoppingIdFromLink("/dashboard-mobile/shopping?list=aaaaaa111111"))
        assertNull(shoppingIdFromLink("/dashboard-mobile/todo"))
        assertNull(shoppingIdFromLink(null))
    }

    @Test
    fun splitsWhatWasTyped() {
        assertEquals(listOf("milk", "eggs", "bread"), splitItems("milk, eggs\n bread ;"))
        assertEquals(emptyList<String>(), splitItems("  "))
    }

    @Test
    fun sharedItemsAskWhereToGo() {
        val c = parseShoppingChoice(JSONObject("""{"lists":[{"id":"aaaaaa111111","name":"Weekly","date":"","open":3}],"default":"aaaaaa111111","missed":["Eggs"]}"""))
        assertNotNull(c)
        assertEquals("aaaaaa111111", c!!.default)
        assertEquals("Weekly (3)", optionLabel(ShoppingOption("a", "Weekly", "", 3)))
        assertNull(parseShoppingChoice(null))
        assertEquals("new", shoppingConfirm("new", " Big shop ").getString("target"))
        assertEquals("Big shop", shoppingConfirm("new", " Big shop ").getString("name"))
        assertEquals(false, shoppingConfirm("aaaaaa111111", "x").has("name"))
    }

    @Test
    fun aPlaceStartsNavigationInGoogleMaps() {
        val p = parseShopping(reply)!!.lists[0].places.single()
        assertEquals("google.navigation:q=35.0123,34.0567", navigationUri(p))
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=35.0123,34.0567", mapsWebUrl(p))
        assertEquals(p, parsePlace(p.toJson()))
        assertNull(parsePlace(JSONObject("""{"name":"x"}""")))
    }

    @Test
    fun theMapPageHasAPinPerResultAndNeverBreaksOutOfItsScript() {
        val p = ShoppingPlace("Lidl </script>", "Protaras", 35.0, 34.0)
        val html = placeMapHtml(listOf(p), emptyList())
        assertEquals(1, Regex("""</script>""").findAll(html.substringAfter("var results=")).count())
        assertEquals(true, html.contains("\"lat\":35"))
    }

    @Test
    fun aStepsListIsKnownByItsKindAndMarker() {
        assertEquals("shopping", parseShoppingList(JSONObject("""{"id":"aaaaaa111111"}""")).kind)
        val steps = parseShoppingList(JSONObject("""{"id":"aaaaaa111111","kind":"steps","name":""}"""))
        assertEquals("steps", steps.kind)
        assertEquals(true, steps.isSteps)
        assertEquals("Steps", steps.title)
        val d = "• Pack bags\n• Lock up\nchurch-drive-shopping:aaaaaa111111 steps"
        assertEquals(true, isStepsTask(d))
        assertEquals(false, isStepsTask("• Milk\nchurch-drive-shopping:aaaaaa111111"))
        assertEquals(false, isStepsTask(null))
        assertEquals("aaaaaa111111", shoppingIdOf(d))
        assertEquals("2 to do", shoppingNote(d))
        assertEquals("Steps", shoppingNote("church-drive-shopping:aaaaaa111111 steps"))
    }

    @Test
    fun readsHowManyAreInTheTrolleyAndHowManyWereMissing() {
        val o = JSONObject(
            """{"mine":"Jamie","missed":[{"text":"Oat milk","qty":2},{"text":"Eggs"}],"people":["Jamie"],
            "lists":[{"id":"aaaaaa111111","name":"","people":["Jamie"],"main":true,"items":[
              {"id":"i1","text":"Oat milk","status":"open","qty":3,"got":2},
              {"id":"i2","text":"Pepsi Max","status":"bought","qty":2,"orig":3,"twin_of":"x"}]}]}""",
        )
        val s = parseShopping(o)!!
        assertEquals(mapOf("Oat milk" to 2), s.missedQty)
        val items = s.main!!.items
        assertEquals(2, items[0].got)
        assertEquals(0, items[0].orig)
        assertEquals(3, items[1].orig)
        assertEquals("x", items[1].twinOf)
        assertEquals(0, items[1].got)
    }

    @Test
    fun aShopArrivalLinkAsksForShoppingMode() {
        assertEquals(true, Regex("[?&]mode=shop\\b").containsMatchIn("/dashboard-tasks/shopping?list=aaaaaa111111&mode=shop"))
        assertEquals("aaaaaa111111", shoppingIdFromLink("/dashboard-tasks/shopping?list=aaaaaa111111&mode=shop"))
    }

    @Test
    fun readsThePhotoAnItemCameFrom() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"categories":["Dairy"],"suggestions":[],
            "lists":[{"id":"aaaaaa111111","name":"Shopping","main":true,"people":["Jamie"],"date":"","places":[],"done":false,
              "items":[{"id":"i1","text":"Yoghurt","status":"open","photo":"snap-20261212100000-ab12cd34.jpg"},{"id":"i2","text":"Milk","status":"open"}]}]}""",
        ))!!
        assertEquals("snap-20261212100000-ab12cd34.jpg", s.main!!.items[0].photo)
        assertEquals("", s.main!!.items[1].photo)
    }

    @Test
    fun readsWhatWasBoughtInsteadAndTheRememberedSwaps() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[{"text":"Yoghurt Treats 5","qty":2}],"people":["Jamie"],"categories":["Dairy"],"suggestions":[],
            "swaps":[{"original":"Yoghurt Treats 5","text":"Ehrmann Light 4 pack","qty":2},{"original":"","text":"x"}],
            "lists":[{"id":"aaaaaa111111","name":"Shopping","main":true,"people":["Jamie"],"date":"","places":[],"done":false,
              "items":[{"id":"i1","text":"Ehrmann Light 4 pack","status":"bought","qty":2,"instead":"Yoghurt Treats 5"},{"id":"i2","text":"Milk","status":"open"}]}]}""",
        ))!!
        assertEquals("Yoghurt Treats 5", s.main!!.items[0].instead)
        assertEquals("", s.main!!.items[1].instead)
        assertEquals(listOf("Ehrmann Light 4 pack"), s.swaps.map { it.text })
        assertEquals(2, s.swaps.single().qty)
    }

    @Test
    fun readsAPlaceAndTimePerStepAndWhichStepsAreOverdue() {
        val s = parseShopping(JSONObject(
            """{"mine":"Jamie","missed":[],"people":["Jamie"],"categories":[],"suggestions":[],
            "lists":[{"id":"bbbbbb222222","name":"Errands","kind":"steps","ordered":true,"per_step":true,"people":["Jamie"],"date":"","places":[],"done":false,"overdue":["i2"],
              "items":[{"id":"i1","text":"Buy a card","status":"open","place":{"name":"Frasers Group","lat":53.1,"lon":-1.2}},
                       {"id":"i2","text":"Drop it at school","status":"open","at":"2026-12-13 08:30"}]}]}""",
        ))!!
        val l = s.lists.single()
        assertEquals(true, l.perStep)
        assertEquals(listOf("i2"), l.overdue)
        assertEquals("Frasers Group", l.items[0].place!!.name)
        assertEquals("2026-12-13 08:30", l.items[1].at)
        assertEquals(null, l.items[1].place)
    }
}
