// A sample Markdown file for the preview tests.
package com.emberr.presentation.markdownfile.preview

/** One of everything the preview can show. */
val markdownTestSample = """
# Trip plan

This is a plain line with **bold words**, *italic words*, ~~old words~~, ==highlighted words==, ***bold italic***, <u>underlined words</u>, <span style="color: #E53935">red words</span>, `inline code` and a [link](https://emberr.app). It is long on purpose, so you can see how it wraps and how the cursor moves through it.

## Before leaving

- [ ] Book the train
- [x] Renew the passport
  - [ ] Print a copy

> [!warning] Careful
> Back up your photos **first**. This line is long on purpose too, so you can check that wrapped text stays inside the colored box.
> The second line of the callout.
> - [ ] A to-do inside it
> - A list item inside it

<aside>
💡 A plain box with **bold words** inside.
</aside>

> [!tip]
> This callout has no title in the file.

### Packing

- Jacket
- Shoes
  - Walking shoes
1. First stop
2. Second stop

| Day | Place | Cost |
| --- | :---: | ---: |
| Monday | **Lisbon** | 40 |
| Tuesday | Porto |  |

Text right after the table.

> A normal quote
> on two lines.

---

```kotlin
// Says hello
val greeting = "Hello"
println(greeting)
```

The last line.
""".trimIndent()
