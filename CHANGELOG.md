# Changelog

## 1.30.6 (2026-12-12)

- One line about his own month, at the top of the conversation, once a day: a category that came in a third higher than last month, and otherwise the biggest category of the month. Computed on the phone from the ledger, no network and no model, and nothing is shown when the month is too thin to say anything true.
- A new end-to-end test runs a sentence through the reading, the gate, the rows and the real store, and keeps the time it takes, so the next latency claim has a figure behind it.

## 1.30.5 (2026-12-12)

- The phone reads the sentence itself, offline, with no request at all. An ordinary movement («صرفت خمسين دولار عالمطعم») is saved before the sentence finishes, with the same fifteen seconds of «تراجع», and no waiting line is shown because nothing is waited for.
- It reads what it already knows how to read: Arabic number words and digits, dollars and lira, صرفت/دفعت/اشتريت against دخل/قبضت/استلمت, a category from his own list, اليوم and امبارح, and more than one movement in one breath.
- A big number with no currency named is lira, not dollars: «تلاتين ألف عالمازوت» is thirty thousand lira.
- The model is now only the fallback: a sentence the phone cannot place in full, a transfer (which needs two accounts matched by name), and the questions and commands that need language.
- Nothing else changes: the exceptions, the confirm card, the row editor, the budget card and the answers from his own figures are the same.

## 1.30.4 (2026-12-12)

- Fix: the wait. The clip no longer goes to Google at all: the phone writes the sentence down with its own recogniser, and only that short text is sent, which is a few hundred bytes instead of twenty thousand and comes back in about a second. The transcript on the screen is the phone's own.
- If the phone has no Arabic recogniser, or it fails or hears nothing, the assistant falls back to sending the clip exactly as before, so nothing breaks on a device without the service.
- The hedge, the second model and the minute ceiling are unchanged, and so are the exceptions, the undo and the answers from his own figures.
- Nothing else changes: the conversation, the saved card, «تراجع», the budget card and the list.

## 1.30.3 (2026-12-12)

- Fix: the app could crash when the second call of the race was cancelled. The pool thread that was interrupted threw InterruptedException with nothing catching it, and that killed the process. A cancelled attempt is now a normal, silent outcome: the interrupt is caught, the flag restored, nothing is logged as a crash and no error is shown, and the answer that won is untouched.
- A cancelled call can no longer reach the screen or the ledger: only the returned answer is used, once.
- New tests: three calls go out, the two losers are cancelled mid-flight, no exception escapes the race, and exactly one answer with one movement comes back. A race where nothing answers in time still says the wait ran out.
- Nothing else changes: the six-second hedge, the second model, the minute ceiling, the exceptions, the undo and the answers from his own figures.

## 1.30.2 (2026-12-12)

- Fix: the wait for the model could be long. The same clip measured 1.6, 5.4 and 41 seconds on three runs, so a single request had an unbounded tail. The assistant now gives the first call six seconds on its own; if it has not answered by then, the same clip goes out again beside it, and a third call on a second model if that one is slow too. The first answer that carries movements wins, the others are disconnected, and nothing can run past a minute: measured on a slow day the service itself took 40 to 53 seconds for one short clip, so a tighter ceiling would have thrown away answers that did arrive.
- A typical utterance still makes one call: the extra ones only happen when the first is slow. Worst case is three calls for one sentence.
- The wait shows «أفهم اللي قلته…» with the seconds counting from the first one.
- Nothing else changes: the exceptions, the default account, the undo, the answers from his own figures and the list.

## 1.30.1 (2026-12-12)

- Fix: a sentence that named no account did not save itself. «صرفت اليوم خمسين دولار على مطعم» opened the card with «الحساب مش محدد» at the top and then filled the account with كاش anyway, which contradicted itself. An unnamed account is not a question: it now resolves to the same default the card uses (the last account used, else the first one) and the movement saves straight away with «تراجع».
- The exceptions are now exactly these: no amount, a confidence under 0.8, a figure that disagrees with the words, a category it cannot place, an account that would go under zero, and a transfer missing an end. Every reason it shows names the real one.
- Fix: the first voice note of a session was slow. The assistant now warms the connection and the model the moment the bubble is tapped, and the wait shows «أفهم اللي قلته…» with the seconds counting from the first one instead of a still sheet.
- Nothing else changes: the conversation, the undo, the answers from his own figures, the budget card and the list.

## 1.30.0 (2026-12-12)

- New: the assistant is a conversation. His turn shows what he said and that it came from his voice, the assistant answers on the other side, and a compact composer keeps the microphone as the first control with typing second.
- New: it answers questions about his own data, computed on the phone: «قدّيش صرفت عالبنزين هالشهر؟» comes back with the figure, how many movements it counted, and those movements in a list he can open. The model is only handed that figure and writes the sentence around it; it never produces a number.
- New: it does things. A clear sentence is saved straight away, with a real «تراجع» for fifteen seconds that removes exactly what that turn wrote. When the window has gone the line says «فات وقت التراجع» instead of pretending.
- New: it asks instead of guessing. No amount, a confidence under 0.8, a figure that disagrees with the words, a category it cannot place, an unknown account, an account that would go under zero, or a transfer missing an end all fall back to the confirm card or the list, and a clip with several movements saves only if every row passes.
- New: when it cannot answer, it says so in one honest line and offers the closest thing it can do, instead of inventing an answer.
- The conversation keeps a short history on the phone and nothing about the movements leaves it.
- Nothing else changes: the recording, «خلّصت», the pill, the list and its per-row editing, and the failure lines.

## 1.29.0 (2026-12-12)

- New: one recording can hold several movements. «صرفت 20 دولار عالبنزين ورجعت قبضت 1000 دولار راتب» comes back as two movements, not one, and each of them can be edited on its own before anything is saved.
- New: transfers. «حوّلت 100 دولار من كاش لواش» becomes a transfer with a source account and a destination account, never an expense, and a transfer row never carries a category.
- New: the answer is a list. The request now asks for the transcript, a confidence and an array of movements, each with its kind (expense / income / transfer), its amount, currency, category, two accounts, day and its own words. A movement with no usable amount or a confidence under 0.5 is dropped instead of guessed, and the rest are kept.
- New: the sheet is the approved list: the transcript of the whole clip in one card, then one card per movement with its kind, its category or «من كاش إلى واش», its own words, the amount, the day and the account, a pencil on every row, and «حفظ الكل» which writes them all in one go. The amount check runs per row, and the overdraw question still comes before a save that would take an account under zero.
- One movement is unchanged: a single-movement clip still opens the card it has always opened.
- Nothing else changes: the lite model and its two-second answers, the auto-stop, «خلّصت», the pill that goes anywhere, and the failure lines.

## 1.28.4 (2026-12-12)

- Fix: the clip was ending itself in the middle of a sentence. 1.28.3 stopped on a flat second and a half of quiet, and a breath or a pause to think is enough of those. Auto-stop is now a state machine with three guards: it must have heard at least 1.2 seconds of voice first, nothing can end in the first second, and the quiet has to last 2.5 seconds. A pause inside a sentence resets the quiet counter and the clip keeps recording.
- New: «خلّصت». The square stop button now carries that word, so the clip can be ended by hand at any moment instead of waiting for silence. The elapsed counter stays where it was.
- The hard cap rises from 15 seconds to 20, because 15 cut a slow sentence short.
- New: the bubble goes anywhere. It used to slide along one edge; now it follows the finger and stays exactly where it is dropped, inside the window with a 12dp margin and clear of the bottom bar, and it remembers that exact spot. At rest it is 66% opaque so it does not block reading, and it comes back to full strength while it is dragged. A short drag still does not open the sheet.
- Nothing else changes: the lite model, the two-second answers, the amount check, the card, the guards and the failure lines are as they were.

## 1.28.3 (2026-12-11)

- Fix: the wait. The assistant now asks `gemini-3.5-flash-lite` instead of `gemini-3.8-flash`, with the shortest thinking pass the API allows. Measured on the same request (same prompt, same schema, same category names, a real Arabic speech clip): 63.6 seconds before, 1.6 to 2.3 seconds now.
- New: the clip ends itself. A second and a half of quiet after the sentence stops the recording, so a movement is one press and one sentence. The hard cap drops from 30 seconds to 15.
- New: the card checks the amount against the transcript before you save. If the sentence says ألف/آلاف/مليون and the figure that came back is under a thousand, or the sentence carries a number that disagrees with it by a factor of two or more, the card shows «تأكّد من المبلغ». It never changes the number and never blocks «حفظ».
- Nothing else changes: the pill, the sheet, the confirm card, the guards and the failure lines are as they were.

## 1.28.2 (2026-12-11)

- Fix: a recording could end in «ما قدرنا نوصل لخدمة Google» while the connection was fine. The request allowed Google 60 seconds, and a measured call to the live model takes 41 to 77 seconds for one short clip, so a slow answer was cut off and reported as a network failure. The request now waits 120 seconds for the answer and only 20 seconds for the connection, so a phone with no network says so in seconds instead of a minute.
- Fix: the wait is no longer one vague sentence. A request that left the phone and ran out of time now says «انتهت مدة الانتظار قبل أن تجيب Google. جرّب مرة تانية.», and «ما قدرنا نوصل لخدمة Google. تحقّق من الاتصال.» is kept for a request that never reached Google: no network, no DNS, a refused socket. An answer we cannot read keeps its own line instead of blaming the connection.
- New: the sheet counts the wait out loud: «جارٍ فهم التسجيل… 12 ث» and a line saying it can take up to a minute, so a slow answer never looks frozen.
- New: the request asks Google for the short thinking pass (`thinkingLevel: low`). The default one is what made a 15-second clip take 77 seconds; with the short pass the same clip answered in 41.
- Nothing else changes: the pill, the sheet, the recording and its 30-second cap, the confirm card, the guards and the failure lines of 1.28.1 are as they were.

## 1.28.1 (2026-12-11)

- Fix: every recording ended in «جواب Google ما كان واضح» and nothing was saved. The cause was the model itself: Google retired `gemini-2.0-flash`, and the API answers 404 for it now. The assistant asks `gemini-3.8-flash` instead, which the API itself points at.
- Fix: the day. The model has no clock and was answering with a date from 2023 or 2024, and the app took it. Today's date now travels in the request, and a day more than a week away from today is ignored in favour of today.
- New: the failure line says which failure it was instead of one vague sentence. A retired or missing model, a blocked answer, an answer that is not JSON, a sentence with no amount in it, and a sentence the model was not sure about each get their own Arabic line, so the next report names the cause.
- Nothing else changes: the pill, the sheet, the recording, the card and the guards are as they were.
## 1.28.0 (2026-12-11)

- New: «مساعد». A small brick-red pill with the word «مساعد» and a chat mark follows you on every screen. Drag it anywhere: it snaps to the nearest edge with a 16dp margin and remembers the edge and the height you left it at. It never covers the last row of a list, and it keeps 88dp of clearance under the list.
- New: press it and the assistant sheet opens: the title, one line saying the audio goes to Google, the last three things you said or saved as chips (a tap opens that movement), and one record button. No text field, no keyboard.
- New: the assistant records inside the app. The first press asks for the microphone with a plain explanation; while recording you see the elapsed seconds, a level bar and the two ways out, and a clip stops by itself at 30 seconds. Cancel throws the clip away without sending anything.
- New: the clip itself goes to Google (Gemini) with the names of your categories, and it answers one JSON object: the transcript, the amount, the currency, the category, the day and how sure it is. Under 0.5 confidence nothing is filled in. Nothing else leaves the phone: no balances, no movements, no notes.
- The result is the same confirm card as before: the sentence, the amount with the $ / ل.ل toggle, الفئة والتاريخ والحساب each with a pencil, and «حفظ». It says «هذا ما فهمه الذكاء الاصطناعي من كلامك» because that is where the reading came from.
- No key in the settings means no recording: the sheet says «المساعد يحتاج مفتاح Gemini من الإعدادات» and offers the settings, instead of recording and failing afterwards.
- Every failure stays on the sheet in Arabic and saves nothing: no connection, a wrong key, a spent quota, a clip it could not understand, or a clip too short to be a sentence.
- The old «إضافة بالصوت» pill and its keyboard field are gone: the assistant is the one way in.
## 1.27.0 (2026-12-11)

- New: an optional second reading of the sentence, through Google's Gemini, for the sentences the device cannot read. It is off until a key is put in «الإعدادات → الفهم بالذكاء الاصطناعي», and with no key nothing leaves the phone at all.
- How it works: the sentence still goes to the local parser first. Only when that finds no amount, or cannot name a category, and only when a key is set, is that one sentence sent to Gemini Flash, which answers with an amount, a currency, a category, a day and a confidence. The confirm card is the same card, and it says «هذا ما فهمه الذكاء الاصطناعي من كلامك» so it is clear where the reading came from.
- What leaves the phone: the sentence and the names of your categories. No balances, no movements, no notes from other movements, nothing about the phone. The sheet and the settings both say so in one line before anything is sent, and the key itself stays on the phone and is not in the backup.
- Every way it can fail — no network, a wrong key, a quota, an answer that is not the shape we asked for, a low confidence — leaves the card to be filled by hand exactly as before. The movement is never blocked and nothing is saved without «حفظ».
- Nothing else changes: the pill, the sheet, the local parser and the card are as they were in 1.26.1.
## 1.26.1 (2026-12-11)

- The voice entry now listens through the keyboard's own microphone instead of the phone's speech service. On Kira's phone that service has no Arabic installed, and he does not want a speech model inside the app or downloaded into it, so the app stops trying to listen itself: pressing «إضافة بالصوت» opens a small field with the keyboard already up and the hint «اضغط المايك عالكيبورد واحكي». He taps the keyboard's mic, says the sentence, and the words land in the field.
- Everything after that is unchanged and still on the device: «متابعة» reads the sentence with the same local parser (amount, currency, category, day) and shows the same confirm card, where every field stays editable before «حفظ».
- The field is a normal text field, so the sentence can be typed by hand or corrected where the keyboard misheard it. Closing an empty field does nothing at all.
- No microphone permission is asked for any more, and the app no longer declares the recognition service: Daftar itself does not record and makes no network call for this feature.
- Nothing saved changes shape, and the movements list, the pill and the card are exactly as they were.
## 1.26.0 (2026-12-11)

- New: إضافة الحركة بالصوت. A brick-red pill «إضافة بالصوت» floats over the movements screen; press it, say the sentence the way you talk («صرفت عشرين دولار عالبنزين»), and the app shows what it understood before it saves anything.
- The listening sheet shows the sentence while you are still talking, with a level meter, «إلغاء» and one stop button. It is the phone's own recogniser that listens: no model is added to the app, the APK does not grow, and Daftar sends nothing anywhere itself. Arabic is asked for first (Lebanese Arabic), and the on-device recogniser is preferred when the phone has one; if it says it needs the network, the sentence is retried once with the network allowed.
- Every way it can fail is a sentence, not a crash or a dead button: no recogniser on the phone, Arabic not available, the microphone permission, the network, silence, or a busy recogniser. The app keeps working exactly as before.
- New: the confirm card. The amount is the hero with the $ / ل.ل toggle already set to what was heard, then الفئة والتاريخ والحساب, each row with a pencil, then «حفظ» and «تعديل». The sentence itself is shown at the top so the reading can be checked against what was said.
- New: the reading happens on the device. The amount comes from digits (Arabic-Indic too) or from the Arabic number words people actually say (عشرين، مية وخمسين، عشرين ألف، ألفين), dollars keep cents and lira stay whole as everywhere else in the app, the currency comes from دولار/ل.ل/ليرة, and a sentence with no currency keeps the last one used. The category is found from the words spoken (بنزين، سوبرماركت، كهربا، اواعي…), from the user's own categories, or from a word they already used on an earlier movement. The day defaults to today, and أمس / مبارح / قبل مبارح are understood. Anything not recognised becomes the movement's note instead of being thrown away.
- New: the pill steps aside while the list is being read downwards and comes back when the list is scrolled up or stops, and the movements list now keeps enough room at the bottom that the pill never covers the last movement.
- The card keeps every rule the app already had: the account starts as the last one used, a save that would take the account below zero asks first, and the movement is an ordinary movement afterwards.
- Nothing saved changes shape: a voice movement is a normal movement, so older versions and old backups read it as before. The web review build has no voice entry.
## 1.25.1 (2026-12-10)

- Fix: the side drawer could not be scrolled, so on a 720x1600 phone the list stopped at «الوسوم» and everything under it, «الإيصالات» included, could not be reached at all. The entries now scroll under the drawer's fixed header, and every one of them opens.
- «الإيصالات» moved up beside «الحركات», where it belongs with the movements and where it is on screen without scrolling. The rest of the order is unchanged: الرئيسية، الحركات، الإيصالات، الميزانيات، الأهداف، المتكررة، مسار الدخل، الديون، التقارير، الإحصائيات، الفئات، الوسوم، سعر الصرف، الإعدادات.
- Nothing else changes: no saved data, no ledger shape, no backup.

## 1.25.0 (2026-12-10)

- New: receipts ("الإيصالات"). A movement can carry a photo of its receipt or a screenshot of a transfer, up to three, so the proof of what was paid sits with the record and is one tap away when someone disputes an amount.
- New: "الإيصالات" in the side drawer. A shelf of the receipts as paper prints, two to a row, each with its movement and amount under it; chips for "الكل", "هذا الشهر" and "بلا إيصال · 8", and a dashed card at the end that opens the movements still missing a receipt.
- New: the movement form has a receipt block under the categories. "+ صورة" opens three ways in: the camera, the phone's own gallery, or one of the receipts already on file. Each print carries an x to take it off the movement, and a tap shows it bigger.
- New: the movements list marks receipts. A movement with a photo shows the print itself at the end of its row; one without shows the dashed gap, so the holes are visible at a glance. Two chips above the list switch between everything and the movements with no receipt yet.
- New: opening a receipt full screen shows the photo, the movement it belongs to with "افتح الحركة", and share / replace / delete.
- Where the photos live, and the one line every screen repeats: they are kept in the app's own folder on the phone, never in the gallery, and they are copied with the Google Drive backup, so restoring on a new phone brings them back. The JSON file export, the CSV and the PDF statement are text only and do not carry them.
- The Drive copy is now a zip when the ledger has photos (`daftar-*.zip`: the ledger and a `receipts/` folder). A ledger with no photos still goes up as the plain JSON file every older version can read, and older copies still restore.
- Photos are shrunk to 1600px and JPEG 85 on the way in, so a receipt stays legible and a hundred of them stay small enough to copy daily. Deleting a movement keeps its photo for a day, so the undo still finds it.
- Nothing saved changes shape for an older version: each movement gains an optional `pic` list of file names, and a file without it reads as a movement with no receipt. The web review build has no receipts.

## 1.24.0 (2026-12-10)

- New: tags ("الوسوم"). A movement can carry a short label like عيد, سفر or بيت. A tag is not a category: the movement keeps its category and its account, and the tag cuts across them, so "كم صرفت في العيد" is one tap even when the money went through four categories.
- New: the movements list carries the tags as paper tabs above the list. Tapping a tag filters to it, tapping it again clears it, and a small control beside the tabs groups the list by tag instead of by week. The active tag also shows as one of the applied filters, so a filtered list always says why it is short.
- New: "الوسوم" in the side drawer. Every tag with how many movements carry it and what it cost this month, a tag made in place (name and one of six paper colours), a tag renamed or recoloured in place, and a tap on a card opens that tag's movements. Deleting a tag takes it off its movements and deletes none of them, and the confirmation says so.
- New: the movement form and the quick entry have a tag row under the categories. Tags already on the movement show with an x, "+ وسم" opens the rest, and a new tag can be made there without leaving the form; a tag made that way is saved at once, so the next movement can use it too.
- New: the filter sheet has a "الوسوم" section, so a tag can be combined with a date range, an account, a category or an amount.
- Every screen follows the app's own look: light paper and near-black, six tag colours picked for both.
- Nothing saved changes shape for an older version: tags live in a new `labels` list and each movement's `lbl`, and a file without them reads as a file with no tags. The web review build has no tags.

## 1.23.0 (2026-12-09)

- New: an opening screen for the app, "الغلاف بينفتح". The notebook rises into place, its cover swings open around the spine, «دفتر» and its red rule appear, and the thin rule at the bottom fills as the app gets ready. About a second and a quarter, then the home screen fades in.
- The opening screen follows the app's own look setting: light paper in light, near-black in dark, so a phone in night mode does not flash cream.
- On Android 12 and newer the system's own moment before the app draws is set to the same paper colour with no icon, so the app opens on one continuous surface instead of an icon, a flash and then the animation.
- The wordmark on the opening screen is Amiri (SIL Open Font License, see docs/FONT-Amiri-OFL.txt). Every other word in the app is still Cairo.
- Nothing saved changes shape, and the web review build has no opening screen.

## 1.22.0 (2026-12-09)

- New: a quicker way to record an income or an expense. "إضافة سريعة" opens on the amount with the app's own calculator keypad already open under it, so a movement is: type the amount, tap a category chip if you want one, save. The full form stays one tap away behind "تفاصيل" at the top, for a transfer, a chosen time or a linked income.
- New: a movement can be saved with no category at all. It is then "بدون فئة", and the movements list puts a "صنّف" button on it that opens "صنّف الحركة": one tap on a chip and it is classified. Nothing is guessed for you and nothing is blocked.
- New: the note suggests a category. If an earlier movement of the same kind had a note with the same word (three letters or more), its category shows as "فئة مقترحة: ..." under the chips, and one tap takes it. With no such history there is no suggestion.
- New: a category can be made without leaving the screen. The "+" chip at the end of the chips row turns the keypad into the category card (name, colour, icon), and the movement is saved with it.
- The screen keeps the app's rules: the same keypad (no "=" key; the save button works out an open sum like 120+30), the same currency switch, the same account and date defaults, the same warning before an account goes below zero in that currency, and dollars and lira are still never mixed.
- Nothing saved changes shape: a quick entry is an ordinary movement, and "بدون فئة" is a movement with an empty category, which every older version and every backup already reads. The web review build has no quick entry.

## 1.21.0 (2026-12-09)

- New: a home-screen widget. It shows the nearest debt that has a date, in the app's own words ("أحمد · اليوم · 18:30", or "متأخر 2 يوم" in red), the amount and which way it goes ("لي عنده $50" in green, "له عندي" in red), how many debts are due today, and a small line with the time Daftar last checked. Tapping it opens the app. Nothing is stored for it: every draw reads the ledger on the phone, so it can never show an old balance, and it sends nothing anywhere.
- The widget is also a way back into the alarm, which is why it exists. Every time Android refreshes it (about every half hour while it sits on the home screen) Daftar sets its alarms again and says what came due while the phone had it frozen. HiOS takes the alarms away from a frozen app, and a widget refresh is one of the few moments the system still hands it a turn.
- New: Daftar also wakes when the phone's own alarm clock changes (an alarm set or cleared), and after a restart, an update, a time change or a time zone change it now catches up on what came due instead of only setting the alarms again.
- The widget follows the phone's light or dark look, and uses the app's paper colours and Cairo font. It has no switch of its own: the app's in-app look setting cannot reach a widget, so the phone's night mode decides.
- Where the limit still is, in plain words: a refresh is a chance, not a promise. If HiOS freezes Daftar completely, the widget keeps showing the last thing the app knew until the phone lets it run again. The line at the bottom ("آخر فحص 15:42") is there so a phone that is holding the app back is visible instead of silent.
- Nothing saved changes shape, and the web review build has no widget: it is an Android surface.

## 1.20.2 (2026-12-09)

- New: the first unlock after the phone froze the app sets the alarms again and says what came due while Daftar was frozen. HiOS (TECNO, Infinix, itel) freezes a background app and takes its alarms away without telling it, which is why a reminder set for a minute could stay silent until Daftar itself was opened. It now arrives at the next unlock: late, but not lost. No permission is involved, and an unlock never runs the update check, so it costs nothing on the network.
- New: "اختبر تنبيهاً بوقت محدد" on the notifications page. It sets an alarm one minute ahead on exactly the path a debt reminder takes, then says whether it arrived, so a phone that drops alarms can be told apart from a phone that blocks notifications.
- New: the status block on the notifications page now shows the alarms themselves: the next armed minute, the last minute an alarm actually reached the app, and, in red, a minute that went past without its alarm ever arriving (the system took it away).
- Nothing saved changes shape: the new values live in the app's own preferences, not in the ledger or the backup.

## 1.20.1 (2026-12-09)

- Fix: a debt saved with a due time was announced the moment it was saved ("دين يستحق اليوم") instead of at that time, and the alarm for the minute then had nothing left to say, so no notification arrived at the time. A debt with a time now stays quiet until its minute: saving it no longer uses up the day's one alert, and if the phone was asleep or the app stopped at that minute, the next background check announces it.
- Fix: the reminder for a due time now also arrives while Daftar is open at that minute. Before, a background check stayed silent whenever the app was on screen.
- The alarms are set again every time the app opens, and again when exact alarms are allowed in Android settings, so a phone that stopped the app in the background (HiOS) picks the next check up as soon as Daftar is opened.
- The notifications page keeps its "المنبّهات الدقيقة غير مسموحة" line when Android withholds exact alarms, and now says what that means for a debt with a time.

## 1.20.0 (2026-12-09)

- The optional due date on a debt can now carry a time as well. The same row takes the date on the right and the time on its left, and one "مسح" clears both. The time follows the 12/24-hour setting and is saved in 24 hours, like every other time in the app. A date without a time works exactly as before, so a debt can still be due "on the day".
- A debt saved with a due time gets its reminder at that minute instead of waiting for the 09:00, 13:00 or 18:00 check. Alerts still stay quiet between 22:00 and 08:00, so a time in those hours is announced at the first check after 08:00. The day-before and overdue reminders are unchanged, and the same debt is never announced twice in one day.
- The due time now shows beside the due date on the person page, in the home "أقرب استحقاق" line, on the person cards and in the PDF statement.
- Nothing saved changes shape. The new `dueTm` field is written only when a time is set: old backups restore exactly as before, and an older version of Daftar reading a new backup ignores the extra field. The web review build asks for the time too.

## 1.19.5 (2026-12-09)

- The app now speaks clear standard Arabic instead of the Lebanese dialect, so the same words read naturally for any Arabic speaker. Examples: "بكرا" became "غداً", "ما في نتائج" became "لا توجد نتائج", "ما في نسخة احتياطية بعد" became "لا توجد نسخة احتياطية بعد", "جرّب فلتر تاني أو العملة التانية" became "جرّب فلتراً آخر أو العملة الأخرى", "رح تنحذف" became "ستُحذف", "هلق" became "الآن", "مش صحيح" became "غير صحيح".
- The words Kira chose stay exactly as they are: "لي عنده / له عندي", "سلّفت / استلفت / سدّد لي / سدّدت", "مسدّد", "حساب مغلق", and every currency name and symbol (دولار، ليرة، ل.ل). No amount, balance, total or saved entry changed: the wording is built when shown, never stored.
- The same wording is used in the WhatsApp reminder, the PDF statement, the notifications, the update card, the crash report page and the web review build. docs/vectors.json was regenerated from docs/gen_vectors.py so both test suites read the new text.

## 1.19.4 (2026-12-09)

- Fix: on the people and debts screen, a person who owes you was labelled "له عندي" (the opposite). Now green rows say "لي عنده" (he owes me) and red rows say "له عندي" (I owe him). The amounts and totals were always right; only that word was wrong.
- New: a name search field on the people and debts screen ("ابحث بالاسم"), under the two totals. It ignores diacritics and letter forms (أ/إ/آ/ا, ة/ه, ى/ي), works together with the الكل / لي / عليّ tabs and the $ / ل.ل switch, and has a clear button. The totals above it do not change while searching.
- Movement titles for debts now read: "سلّفت خالد", "استلفت من مجد", "سدّد لي خالد", "سدّدت لمجد". They are built when shown, so older movements get the new wording too and nothing saved is rewritten. Entries saved before 1.7 have no recorded kind, so they keep "لي عنده / له عندي" plus the name.
- The four buttons when adding a debt now read: سلّفت (أعطيته مبلغ), استلفت (أخذت منه مبلغ), سدّد لي (ردّ لي مبلغ), سدّدت (رددت له مبلغ). On the person page the button "رجّعلي" became "سدّد لي".

## 1.19.3 (2026-12-09)

- The notice about a new version of Daftar is checked about every hour instead of every 3 hours (a small background job of its own, needs internet only). It still stays quiet between 22:00 and 08:00 and while the app is open, and it follows the same two switches. The check sends GitHub the version it saw last time, so when nothing changed GitHub answers "not modified": almost no data or battery, and it does not count against GitHub's limit. The other notification checks (3-hour job, 09:00/13:00/18:00 alarms, evening reminder) are unchanged. Android, and HiOS on some phones, can still delay background jobs, so "about hourly" is not a guarantee.

## 1.19.2 (2026-12-09)

- Fix: on phones with a bigger system font or display size the $ / ل.ل switch was cut off at the bottom of the amount panel. The amount panel now keeps a minimum height that grows with the font size, and the screen above the keypad scrolls when there is not enough room, so the switch is always whole. New tests draw the screen at 1.3x and 2x font size and check the switch stays inside the panel.
- The save button was shown twice (top corner and a wide key at the bottom). Only the one at the top stays, and the wide bottom row is gone, so the freed space goes to the screen above the keypad. There is no "=" key: with a sum open (for example 120+30) the panel shows the running result and the top "حفظ" button works it out and saves it.

## 1.19.1 (2026-12-09)

- Fix: on the expense screen the $ / ل.ل currency switch was squeezed out of the amount panel and could not be seen or tapped. The income-link row takes a row the income and transfer screens do not have, which left the panel too short for the big amount plus the switch. When the panel is short the amount now shrinks, so the switch always shows and taps. Income and transfer screens keep the large amount.

## 1.19.0 (2026-12-09)

- The add and edit movement screen is redesigned. The amount sits in a large panel tinted by the type (green for income, red for expense, dark for transfer) with the calculator line and the currency switch inside it. The selected tab fills with its colour. A clear filled "حفظ" button sits in the top corner next to the title.
- The most-used categories show their icons. The keypad has a wide key at the bottom: "=" while a sum is typed, "حفظ" otherwise, so the fast path is amount, category, save. The operator keys take the type's tint.
- A notice when a new version of Daftar is out, even with the app closed. The background check that already runs (the 3-hour job and the 09:00, 13:00 and 18:00 alarms from 1.18.2) now also asks GitHub for the latest release and announces a newer one once, between 08:00 and 22:00. Tapping it opens Daftar, whose update card does the download. It follows the existing "التحقق من التحديثات تلقائياً" switch and has its own switch on the notifications page ("تحديث التطبيق"). If there is no network the check is silent and tried again at the next run.
- Nothing else changed: calculator, currency switch, account, category, income link, the below-zero warning, light and dark, Western digits. Dollars and lira are still never mixed.

## 1.18.2 (2026-12-09)

- Notifications you can check: the notifications page now opens with a status block: whether Android allows notifications, whether the battery setting may delay the background check (with a button that opens Android's battery list), and the time of the last background check. A red line means something is likely stopping notices.
- On phones that close background apps on their own (HiOS on Tecno/Infinix/itel, HyperOS/MIUI on Xiaomi/Redmi/POCO) the status block gives step-by-step hints in Arabic and a button that opens the maker's autostart page, falling back to the app's own settings page.
- Alarms on top of the 3-hour job: the app now sets Android alarms for the next check (09:00, 13:00, 18:00) and for the evening reminder, which still run in sleep mode. They are set again after a restart, an update or a clock change, and the app also checks everything each time it opens. Exact alarms need Android's "alarms" permission (the status block has a button); without it the alarms may come a few minutes late.
- The test button now answers: a message says the test was sent, or that Android has notifications blocked and opens its settings.
- A quiet notice (no sound) when the automatic Google Drive copy is saved, once a day, with its own switch on the page ("نجاح النسخ على Drive"). Before, only a failed copy produced a notice, so a good copy showed nothing.
- The page now says plainly when notices come: a debt with a due date, a budget at 80%, a repeating movement, or a Drive copy result. With none of these there is nothing to announce.

## 1.18.1 (2026-12-08)

- A warning before a save that would take an account's balance below zero in that currency. Example: the cash account holds $500 and no lira, and an expense is saved in lira — the app now asks first: "ما في ليرة بهالحساب" (or "الرصيد ما بيكفي" when there is some but not enough), with "كمل" to save anyway and "غيّر العملة" to flip the movement to the other currency. It covers expenses and transfers, new and edited; an edited movement frees its own amount before the check. The other currency is never touched and nothing is converted.

## 1.18.0 (2026-12-08)

- Money trail ("مسار الدخل"): a new row in the side drawer shows every income with one bar: what was spent (red), what was moved to other accounts or goals (amber) and what is left (green), with the percentage left. Tap an income for the detail: the income, its expenses grouped by category (tap to fold), its transfers with the account they went to, and the net amount left.
- The link is automatic. Each expense and transfer takes its money from the oldest income that still has some left, and moves on to the next income when that one runs out. Old movements are linked by the same rule the first time you open the trail, with nothing converted or changed in your data.
- Manual choice: when adding or editing an expense or transfer a new "الدخل" row opens the "ربط بدخل" sheet: "تلقائي: الأقدم أولاً" or one chosen income with what it has left. Editing an income also has a "مسار هذا الدخل" row.
- Deleting or editing a movement frees its money again. Dollars and lira are never mixed: each income only pays for movements in its own currency.
- Backups: the few manual choices are saved as an optional "pins" list. Old backups and old versions open as before.

## 1.17.2 (2026-12-08)

- The quick settle ("تسديد سريع") answers back. Pressing it with no person chosen used to change nothing on the screen; now it says to pick a person and offers the people who actually have an open balance as one-tap chips. It also prefills when the name is typed by hand (before, only the recent-people chips triggered it), and pressing it for a person with no open balance says so instead of staying silent. Nothing is saved by itself; the fields stay editable before saving.

## 1.17.1 (2026-12-08)

- Income has sub-categories too: راتب، عمل حر، هدية، إيجار مقبوض، عوائد استثمار and استرجاع each open into ready-made subs, exactly like the expense side. Old income movements keep their category; the main category is the "عام" row inside the group.
- Easier to reach the category editing: a "الفئات" row in the side drawer, and a "تعديل الفئات" button at the bottom of the category list inside an add or edit movement, next to "+ فئة جديدة".
- Icon library fix: the 200 new icons were all filed under the طعام group, so the picker's group chips showed nothing under the other groups and every new icon took the same brown automatic colour. Each icon now sits in its real group (12 groups) and takes that group's colour.

## 1.17.0 (2026-12-08)

- Main categories with sub-categories. The expense list now has 13 main groups (food and drinks, shopping, housing, transport, vehicle, life and fun, communication, financial costs, investments and others) with ready-made sub-categories under each. A new "الفئات" row in the settings opens them: tap a group to see its subs, the pencil edits one, and you can add your own main or sub category.
- The edit screen has the icon, the name, the main category it sits in, its nature (ضروري، اختياري، ترف), a colour and a show/hide switch. Built-in categories can be renamed, recoloured and hidden, but not deleted; your own can be deleted and their movements move to the parent.
- Over 200 icons in 12 groups with a search box (a full-screen picker for categories, and a "كل الأيقونات" list under the old 24 in the account and goal forms). The icons are Material Design Icons (Apache-2.0, licence in docs/ICONS-MDI-LICENSE.txt). The old icons look the same.
- Statistics: tap a main category in the spending card to see its sub-categories.
- Nothing is lost: every old category id stays, so old movements, budgets and backups keep working. Old backups open as before.

## 1.16.0 (2026-12-08)

- Crash reports that stay on the phone. If the app ever crashes, the report is written on the phone at that moment and a small screen opens in its own process, offering to share the report by hand (WhatsApp and so on). That works even when the app itself cannot reopen.
- The report is technical only: the error type and its place in the code, the app version, the phone model and the Android version. Never an amount, a name or anything from the ledger, and nothing is sent anywhere by itself.
- The saved report is kept in the settings under "تقرير الأعطال": read it, share it or delete it.
- No new permissions, no server. The crash screen stops opening after three crashes in two minutes so it cannot loop, and it falls back to plain text so it cannot crash itself.
- The settings menu gained the "تقرير الأعطال" row; every other screen is unchanged (the test run compares the light pictures byte for byte).

## 1.15.0 (2026-12-08)

- Account card colours. When you add or edit an account there is a new "لون البطاقة" row with 10 ready colours; the chosen one shows a tick. The card, its dot in the lists and the account chips use it. All the colours read well in light and in dark
- Accounts you already have keep exactly the colours they have now until you pick another one. Backups keep the colour. A backup made by an older version still opens (its accounts just keep their usual colours)
- Nothing else changed: the test run draws every screen before and after and checks the light pictures are identical, except the account form that gained the colour row

## 1.14.0 (2026-12-08)

- Dark mode. A new "المظهر" section in the settings: تلقائي (follows the phone), فاتح or داكن. The default is تلقائي
- A warm dark look in the same style as the light one: warm near-black paper instead of pure black, cream text, and softer green, red and blue so the amounts stay clear. Every screen has it: home, movements, debts, statistics and charts, recurring, budgets, goals, notifications, settings, the add sheets, dialogs, date pickers and the lock screen. The status bar and navigation bar follow it
- The light look is unchanged. The test run draws every screen before and after this version and checks the light pictures are identical, byte for byte
- Colour pairs (text on paper, green and red amounts, buttons) are checked for contrast in a test. Saved data, the app lock and backups are untouched. The choice is kept on the phone and is not part of the backup

## 1.13.0 (2026-12-08)

- New notifications, all local to the phone (no server, nothing leaves your data). A new "الإشعارات" page in the settings turns each kind on or off:
  - Debt reminders: the day before a due date, on the day, and once when a debt is overdue (only while the balance is still open)
  - Repeating movements: a notification when one lands ("نزل مصروف متكرر: إيجار البيت"). They are now also created in the background every few hours, so you no longer have to open the app for them to land
  - Budgets: when a budget reaches 80% and when it goes over
  - An optional evening reminder to write down your spending, at a time you choose (off by default; skipped on a day you already wrote something)
  - A notice if the automatic Google Drive backup fails (once a day at most)
- Privacy: on a locked screen a notification only says that there is something to look at. Amounts show there only if you turn on "إظهار المبلغ على شاشة القفل"
- Android asks for the notification permission once, the first time. If it is blocked, the page says so and opens Android's settings
- Nothing is sent between 10 pm and 8 am except the evening reminder at its own time. The first time the app starts with this version it only notes the debts and budgets already due, so you are not hit by old news
- The app opens with what the background run saved. Existing data, the app lock and backups are untouched

## 1.12.1 (2026-12-08)

- Tested with six months of made-up data (about 460 movements, 14 people, 6 accounts, dollars and lira, debts, budgets, goals, transfers and recurring rules). Balances, statistics, backup and restore, and the recurring catch-up all matched an independent recount
- Fixed: a big lira balance (hundreds of millions) lost its "ل.ل" mark on the home account tiles, the account page and the debts list. Long amounts now shrink to fit
- Fixed: a person's name was cut to "…" next to a long amount because the due-date badge shared its line. The badge now sits under the name
- Faster: the balance trend (stats and account pages) is computed in one pass over the movements instead of re-reading all of them for every day of the chart. With a year of heavy use it was the slowest thing in the app
- The sample data lives only in the test code. It is never written to the phone and cannot touch real data

## 1.12.0 (2026-12-08)

- New "المتكررة" in the side menu: expenses and income that repeat by themselves, like rent, a salary or a subscription. Each one has an amount, currency, account, category, an optional name, and a schedule: every month on a day (a short month uses its last day) or every week on a weekday
- The movements are created when you open the app, with their own dates. If you did not open it for a few days, all the missed ones are created, each on its date. Running twice never doubles a movement
- Edit, pause or delete a rule at any time. Movements already created stay, and a changed amount only affects the next ones. Deleting an account deletes its rules
- Rules are part of the backup file and the Drive copies; older backups open as before

## 1.11.1 (2026-12-08)

- تطوّر الرصيد is redrawn: one currency at a time with a $ / ل.ل switch (the two lines on two hidden scales are gone), one step per day instead of a guessed line, the scale anchored at zero, and the start and end values, highest and lowest, and dates printed on the chart. Drag or tap the chart to read the exact balance of any day
- الرصيد حسب الحساب: each currency now has its own bar scale. Before, dollars and lira shared one scale, so a small lira balance could look huge next to the dollars
- The charts move: the trend line, the donut and the weekly bars draw themselves in when a tab opens, tapping a donut part shows its category and amount in the center, and tapping a weekly bar shows that week's total
- تفاصيل الحساب: the 30-day chart gets the same treatment (one currency at a time, drag to read a day)
- The balance numbers themselves are unchanged; new unit tests pin them day by day

## 1.11.0 (2026-12-08)

- New section "الإحصائيات" in the side menu, with three tabs. Periods: شهر، 3 أشهر، سنة
- نظرة عامة: balance trend over the period (one line per currency, each scaled to its own range), balance by account, and balance by currency. USD and LBP always stay separate; nothing is merged
- المصاريف: spending-by-category donut, weekly spending for the last 6 weeks, and the top 5 expenses, per currency ($ / ل.ل switch)
- التقارير: a cash-flow table (record count, daily spending average, average per record, total income, total expenses, net cash flow) with a column per currency, and an income & expense book listing every category with its totals
- الحركات now groups by week: each week header shows the week's income and expense sums; the day groups inside are unchanged
- تفاصيل الحساب: a 30-day balance chart under the balance, and the records list shows the latest 5 with "عرض المزيد" for the rest

## 1.10.3 (2026-12-07)

- While the app lock is on, Daftar is hidden in the recent-apps preview and screenshots are blocked (Android's secure-window flag). Turning the lock off lifts this
- Wrong PINs now cost time. Four wrong tries in a row are free; the fifth waits 30 seconds, then 1 minute, 5 minutes, 15 minutes, and 1 hour from the ninth on. The lock screen shows a countdown and takes no PIN until it ends. The wait is kept on the phone, so closing the app or restarting does not skip it; a right PIN or fingerprint resets the count
- Fingerprint is not delayed (the phone's own biometric limits apply)

## 1.10.2 (2026-12-07)

- Fixes the app closing right after opening in 1.10.0 and 1.10.1. The release build removed a piece WorkManager needs at start-up, so the app crashed before its first screen. Your data was not touched and is back when this version opens
- Every release is now installed over the previous one on an emulator and opened before it is published

## 1.10.1 (2026-12-07)

- Drive keeps only the latest 7 copies. After each successful upload the app deletes the older ones (never before the new copy is saved). Safety copies made before a restore are kept apart: the latest 2
- 1.10.0 kept 14 daily and 14 manual copies; this replaces that rule

## 1.10.0 (2026-12-07)

- Backup to Google Drive. In الإعدادات there is a new card "النسخ الاحتياطي على Google Drive". "ربط Google Drive" links your own Google account once; any Google account works
- After linking, the app saves a copy every day by itself (about once a day when the phone has internet, even if the app is closed), and "انسخ هلق" saves one right away. The first copy is saved when you link
- The copies live in a hidden app folder in your own Drive (the only permission asked is drive.appdata, so the app cannot see your other files). Nothing goes to any server of ours. The newest 14 daily copies, 14 manual copies and 3 safety copies are kept
- "استرجاع من Drive" lists your copies (date and kind) and restores the one you pick, after the usual preview. On a new phone: install, link the same account, restore
- Before any restore, while Drive is linked, the data on the phone is saved to Drive as a safety copy first. If that save fails, nothing is replaced
- "فصل الربط" stops the daily copies; the copies already in Drive stay there
- The file backup and restore still work as before. Backups are not encrypted yet (planned later)
- Privacy policy and home page: https://kira-l-codes.github.io/

## 1.9.0 (2026-12-07)

- Sounds. A soft tick when you tap, a different short sound when you save an income (three rising notes), an expense (two falling notes) or a transfer (one glide up), a general save sound for other things (a debt, a goal, a budget, an account), and a low falling sound when you delete. No music
- The sounds are made by the app itself while it runs, so the app does not grow: there are no audio files
- One switch in the settings (الإعدادات ← الأصوات) turns them all off. It is on by default. They stay quiet when the phone is on silent or vibrate, and follow the phone's volume
- Nothing changes in your data or backups (the switch is a setting on the phone, not part of the backup)

## 1.8.0 (2026-12-07)

- Search and filter in the movements screen (الحركات). A search box at the top finds a movement by its note, category (a sub-category also matches its group, so "طعام" finds "بقالة"), account, the person of a debt, the amount or the date. Several words all have to match. أحمد and احمد, ة and ه, Arabic and Western digits count as the same. The words found are marked in yellow
- A filter button opens a sheet with: type (الكل / دخل / مصروف / تحويل / دين), currency, account, category, period (from / to dates from a calendar, plus اليوم / هذا الأسبوع / هذا الشهر / آخر 3 شهور) and an amount range (once a currency is chosen). Account and category take several choices. The apply button shows how many movements match before you tap it
- The active filters show as chips under the search box; tap a chip to remove it, or "مسح الكل". The filter button shows how many filters are on
- While searching, a strip shows the income and expense of the results (in each currency, never merged) and the number of movements. Transfers, debts and goal money are not counted as income or expense, like everywhere else
- Debts tied to an account are searchable with the rest, and "دين" shows only them. A transfer appears under both of its accounts
- When nothing matches there is an empty state with "مسح الفلاتر"
- Filters are not saved: the screen starts clean each time. Nothing changes in your data or backups

## 1.7.1 (2026-12-07)

- The people tab now follows the approved design ("الأشخاص والديون"): a totals strip with لي عند الناس (green) and عليّ للناس (red) in both currencies, a filter الكل / لي / عليّ, a currency switch ($ / ل.ل), and one coloured card per person: green for what he owes you, red for what you owe, amber for lira, plain for a settled person with a "مسدّد" badge and "حساب مغلق". A person with an open due date shows a chip such as "بعد 3 أيام" ("متأخر" in red when late). The round + button adds an entry
- The donut, the balance chart and the people strip are gone from this tab (reports still has them under the book icon)
- The debts card on the home screen follows the design: both currencies in each block, a line, the net, and the nearest due date in a boxed row
- Nothing changes in your data or backups

## 1.7.0 (2026-12-07)

- Debts and accounts are one: lending or borrowing can now move money in an account. A debt has four actions: سلّفت (I lent), استلفت (I borrowed), رجّعلي (he paid me back), رجّعت (I paid him back). The debt form picks the account ("من حساب" when money goes out, "إلى حساب" when it comes in) or "كاش بدون حساب" when no account is touched. The account is the one you used last, or the first one
- A debt tied to an account changes that account's balance and shows in its movements, in all movements and in the last movements on the home screen (for example "سلّفت أحمد", red when money went out, green when it came in). It is not counted as an income or an expense, so budgets and reports do not change
- The person page shows the account of each entry. An entry with no account has a "ربط بحساب" button that ties it to one (the account balance changes by that amount, and you are told so before you choose)
- The debts card on the home screen shows لي عند الناس (green) and عليّ للناس (red) per currency, the net, and the nearest due date ("أقرب استحقاق"). The people list shows each person's due date
- Debts you already have stay as they were: no account, dollars and lira apart, nothing moves when you update. The entry time (24 hours) is saved with new debts
- Deleting an account no longer deletes the debts tied to it. They stay, with no account. Closing a person's balance only carries entries that have no account, so an account balance never changes by closing
- The backup file adds optional `acc`, `tm` and `k` to a debt. `v` stays 1. Older backups load as before, with the debts unlinked
- Not in this version: a reminder switch for a due date (the app has no notifications yet)

## 1.6.2 (2026-12-07)

- New app icon: a cream notebook with an ink spine on a green and red diagonal (green for لي, red for عليّ). It is an adaptive icon, so it fits round and rounded-square launchers and takes the phone's colour when themed icons are on (Android 13 and later)

## 1.6.1 (2026-12-07)

- Icons you choose: a grid of 24 round icons (star, car, travel, home, phone, laptop, games, gift, health, heart, education, savings, wallet, bank, shopping, food, coffee, transport, fun, gym, pet, kids, repairs, flag) for a goal, an account and your own categories. Budgets show the icon of their category. A new goal starts with a star, not a car. Goals, accounts and categories you already have keep what they show now
- Dates are numbers everywhere, day/month/year (05/12/2026): movements, debts and their due dates, goals, budgets and reports (months show as 12/2026). "اليوم" and "أمس" stay for the last two days. Movements also show the time (18:42, 24 hours). A new movement gets the time it was entered, you can change it next to the date, and movements from before show the date only
- The goal date is picked from a calendar (tap the date), not typed. It shows as day/month/year, for example 01/01/2027, and the same way the same way on the goals list and the goal page. It is stored as a full date. Goals saved before keep their date (the first of their month)
- Adding an amount to a goal now takes it out of the account you pick. It shows in that account's movements as "مساهمة في هدف: name" (red, minus), in the currency you typed. In the other currency than the goal it converts at the typed rate and keeps the amount, the value and the rate used. It is not counted as an expense, so budgets and reports do not change. Deleting the contribution, or its movement, or the goal, gives the money back
- Contributions saved in 1.6.0 stay as records and no balance changes. Nothing moves when you update
- Reports: the donut and the legend show whole dollars, and a slice under 1% shows "<1%". "مواصلات" has its own colour
- The backup file adds an optional `ic` to accounts and categories, `lk` on a contribution, and a movement kind `g` (goal) whose `to` is the goal id. `v` stays 1. Older backups load as before

## 1.6.0 (2026-12-07)

- Budgets: a monthly cap on a category (a group like طعام وشراب counts its sub-categories, or one sub-category like بقالة). Each budget is in dollars or lira. The screen shows the month total card, then each category with spent, remaining, a bar, a yellow "قريب من الحد" from 80% and a red "تجاوزت الحد بـ" over the cap. Month arrows move between months. A budget in lira shows "≈" at the typed rate
- Goals: a savings target with a name, icon, currency, amount and a target month. The goal page has a progress ring, what is left, what to put aside each month, and the contributions. "إضافة مبلغ" records a contribution from an account, in dollars or lira. A contribution in the other currency is converted at the typed rate, and the amount and rate used are kept with it ("≈" shown). Without a rate only the goal's own currency is allowed. A contribution is a record only: it does not change the account balance
- Reports (drawer): spending donut with the total in the centre for this month, 3 months or a year, six months of income against expense, and a comparison with last month including the category that rose most
- The drawer has all eight rows enabled: الرئيسية, الحركات, الميزانيات, الأهداف, الديون, التقارير, سعر الصرف, الإعدادات
- The backup file adds `budgets` and `goals` (with their contributions). `v` stays 1. Older backups restore with none. Debts, accounts and movements are read exactly as before

## 1.5.0 (2026-12-07)

- New look, "دفتر الألوان" (the approved Stitch option B): flat earthy account cards (olive, mustard, dark green, teal, blue), 2px ink outlines with a hard offset shadow, round coloured category icons, bold rounded Arabic type (Cairo, bundled, SIL OFL), no gradients. It covers every screen: home, add, categories, accounts, movements, settings, reports and the debts screens
- Tap an account to open it: its two balances, a month in / out line, a period and currency filter, its own movements, a pencil to edit and a + that opens a new movement already on this account
- Side drawer (the menu button on the home): الرئيسية, الحركات, الديون, التقارير, سعر الصرف, الإعدادات. "الأهداف والميزانيات" is shown as "قريباً" and does nothing
- Exchange rate: one typed rate (lira per dollar), set from the pencil on the total card, the drawer or the settings. With a rate the home shows one combined total "≈ $X" with the rate written under it, and the month summary and the expenses donut count lira at the same rate. Without a rate nothing is combined. The switch "اعرض المجموع المحوّل" turns the combined total off. Balances always stay in their own currency
- The rate is not fetched from the internet and not taken from the currency app: you type it
- The backup file adds `rate` and `showTotal`. Older backups restore with no rate

## 1.4.0 (2026-12-07)

- Daftar now keeps your money too, not only debts. The first screen is a new home, built to match the approved Stitch designs: "حساباتي" account cards (cash, Whish, a bank, each with its own dollar and lira balance), a month summary of income and expense with a $ / ل.ل switch, the last four movements, and a "الديون" card that opens the debts dashboard (the old home, now titled "الديون" with a back arrow)
- The black + button opens مصروف / دخل / تحويل بين الحسابات. The add screen has the three tabs, a big amount with a $ | ل.ل switch, account and category pickers, "most used" category chips, a note, a date and a calculator keypad (+ - × ÷, tap the check to see the result first, tap it again to save)
- Transfers move money between two accounts in the same currency. Nothing is converted
- Categories: a built-in list with sub-categories (طعام وشراب has عام, بقالة, مطاعم ووجبات سريعة, مقهى), search, and "+ فئة جديدة" for your own, optionally inside another category
- Accounts: add one from the dashed "+ حساب" card, give it a current dollar and lira balance, rename it, or delete it (its movements go with it, debts are never touched). "كل الحركات" lists every movement; tap one to edit or delete it
- Your debts are untouched. The backup file keeps the same people and entries keys (older apps still read them) and adds accounts, movements and your own categories. A backup from an older version restores with no accounts
- Update check: no more waiting time between checks (it checks every time the app opens or comes back), and a check that failed no longer counts as a check

## 1.3.0 

- New person screen, built to match the approved Stitch design: a balance card per currency (net, plus what is owed to me and what I owe), a balance-over-time line for this person with its own $ / ل.ل switch and month / 3 months / year, the entries grouped by month with Arabic month names, and a fixed action bar
- Action bar: "لي عنده" (light green) and "له عندي" (light red) open a new entry in that direction, then "تسديد", "تذكير واتساب" and a share icon for the account statement
- The pencil in the header opens a small menu: rename, close the account, delete the person
- Removed from the person screen to match the design: the currency filter chips above the entries

## 1.2.0 

- New home screen, built to match the approved Stitch design: a strip of people (tap one to focus the whole screen on them), a dollar card and a lira card side by side, a donut of how the debts split between people, a balance-over-time line (month, 3 months, year) and the list of accounts
- The donut and the line follow the $ / ل.ل switch on the donut card, so the two currencies are never mixed. The line title shows which currency it is
- Header icons: the book opens the reports, the gear opens the settings
- Removed from the home screen to match the design: the search box, the sort chips, the currency filter and the quick-add chips. The backup line now shows only when a backup is overdue
- Total cards no longer show a net figure

## 1.1.1 

- The home list scrolls fully clear of the quick-add chips, so the last person is no longer hidden behind them

## 1.1.0 

- App lock: a PIN (4-8 digits) or the fingerprint, off by default, relocks after 2 minutes away
- Backup reminder: the home screen shows "last backup N days ago" and turns red when a backup is overdue
- Per-person WhatsApp reminder with a ready polite text of the open balances
- Deleting an entry is instant, with a few seconds to undo
- Settled people (zero in every currency) show a green "مسدّد ✓" badge and dim on the home list
- PDF account statement per person: entries oldest first with the running balance after each, on Android as a saved PDF and in the web build as a print view
- Quick add: the amount box is focused right away, the direction is preset to "لي عنده", the last used currency is remembered, a "تسديد سريع" mode prefills the direction and amount from the person's balance, recent people appear as chips, and an optional due date can be set on any entry (shown in red once it passes)

## 1.0.1 

- Long lira amounts on the person page shrink to fit instead of being cut with "..."
- The net on the home summary shows an explicit minus or plus sign, kept in place in right-to-left text
- The amount box shows thousands separators while typing (100,000), keeps the cursor in place, and saves the plain number

## 1.0.0 

First version.

- Ledger of people and entries in US dollars and Lebanese lira, balances kept per currency
- Add, edit and delete entries, close a balance, search and sort
- Totals on the home screen, simple reports
- Share an account statement
- Backup, restore with preview, CSV export
- In-app update check on every open
