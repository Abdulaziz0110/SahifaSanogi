#!/usr/bin/env python3
"""
Duolar to'plamini yasaydi: app/src/main/assets/duas.json

Arabcha matn hech qachon qo'lda terilmaydi:
  * hadisdagi duolar — "Hisnul Muslim" bazasidan (osamayy/azkar-db, azkar.json) qator raqami va kesish chegarasi bilan
    olinadi, faqat tatvil, qavslar va tinish belgilari tozalanadi;
  * Qur'ondagi duolar — faqat oyat manzili yoziladi, matn va ma'no ilovada mushaf bazasidan olinadi;
  * uchta duo bazada yo'q (saharlik niyati, iftorlik, hanafiy qunut, Qadr kechasi) — ular "ar" da berilgan va
    manbasi ko'rsatilgan.
O'zbekcha o'qilishi (tr) va ma'nosi (uz) shu faylda.

Ishlatish: python3 tools/duas/build_duas.py [azkar.json yo'li]
"""
import json
import os
import re
import sys
import unicodedata
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "duas.json")
SRC_URL = "https://raw.githubusercontent.com/osamayy/azkar-db/master/azkar.json"

CATS = [
    ("tong", "Tong zikrlari", "sun_horizon"),
    ("kech", "Kechki zikrlar", "moon_stars"),
    ("namoz", "Namozda", "mosque"),
    ("namozdan", "Namozdan keyin", "list_checks"),
    ("quran", "Qur'ondagi duolar", "quran"),
    ("hofiz", "Tilovat va hifz", "book_bookmark"),
    ("uyqu", "Uyqu va uyg'onish", "moon"),
    ("kundalik", "Kundalik hayot", "home"),
    ("ramazon", "Ro'za va Ramazon", "calendar"),
    ("safar", "Safar", "forward"),
    ("qiyin", "G'am va qiyinchilikda", "heart"),
    ("istigfor", "Istig'for va tasbeh", "sparkle"),
    ("bemor", "Bemor va marhumlar", "hourglass"),
    ("tabiat", "Yomg'ir, shamol, oy", "sun"),
]

# --- takrorlanadigan matnlar
KURSI_TR = ("Allohu la ilaha illa huval hayyul qoyyum. La ta'xuzuhu sinatuv-va la navm. Lahu ma fis-samavati va ma fil arz. "
            "Man zallazi yashfa'u 'indahu illa bi iznih. Ya'lamu ma bayna aydihim va ma xolfahum. Va la yuhituna bi shay'im-min "
            "'ilmihi illa bima sha'. Vasi'a kursiyyuhus-samavati val arz. Va la ya'uduhu hifzuhuma va huval 'aliyyul 'aziym.")
MUAVVIZAT_TR = ("Qul huvallohu ahad. Allohus-somad. Lam yalid va lam yulad. Va lam yakun lahu kufuvan ahad.\n"
                "Qul a'uzu bi robbil falaq. Min sharri ma xolaq. Va min sharri g'osiqin iza vaqob. Va min sharrin-naffasati fil 'uqod. "
                "Va min sharri hasidin iza hasad.\n"
                "Qul a'uzu bi robbin-nas. Malikin-nas. Ilahin-nas. Min sharril vasvasil xonnas. Allazi yuvasvisu fi sudurin-nas. "
                "Minal jinnati van-nas.")
BAQARA_END_TR = ("Amanar-rosulu bima unzila ilayhi mir-robbihi val mu'minun. Kullun amana billahi va mala'ikatihi va kutubihi va rusulih. "
                 "La nufarriqu bayna ahadim-mir-rusulih. Va qolu sami'na va ato'na, g'ufronaka robbana va ilaykal masir. "
                 "La yukallifullohu nafsan illa vus'aha. Laha ma kasabat va 'alayha maktasabat. Robbana la tu'axizna in nasina av axto'na. "
                 "Robbana va la tahmil 'alayna isron kama hamaltahu 'alallazina min qoblina. Robbana va la tuhammilna ma la toqota lana bih. "
                 "Va'fu 'anna, vag'fir lana, varhamna. Anta mavlana fansurna 'alal qovmil kafirin.")
SAYYID_TR = ("Allohumma anta robbi, la ilaha illa ant. Xolaqtani va ana 'abduk, va ana 'ala 'ahdika va va'dika mastato't. "
             "A'uzu bika min sharri ma sona't. Abu'u laka bi ni'matika 'alayya, va abu'u bi zanbi, fag'firli, fa innahu la yag'firuz-zunuba illa ant.")
SAYYID_UZ = ("Allohim, Sen mening Robbimsan, Sendan o'zga iloh yo'q. Meni Sen yaratding, men Sening bandangman. Qo'limdan kelgancha "
             "Senga bergan ahdim va va'damda turibman. Qilgan ishlarimning yomonligidan Senga panoh so'rayman. Menga bergan ne'matlaringni "
             "e'tirof etaman va gunohimni ham e'tirof etaman. Meni kechir, chunki gunohlarni Sendan boshqa hech kim kechirmaydi.")
TAHLIL_TR = "La ilaha illallohu vahdahu la sharika lah, lahul mulku va lahul hamdu va huva 'ala kulli shay'in qodir."
TAHLIL_UZ = "Yolg'iz Allohdan o'zga iloh yo'q, Uning sherigi yo'q. Mulk ham, hamd ham Unikidir. U har narsaga qodirdir."
RABI_TR = ("Allohumma inni 'abduka, ibnu 'abdika, ibnu amatika, nasiyati biyadika, mazin fiyya hukmuka, 'adlun fiyya qozo'uka. "
           "As'aluka bi kulli ismin huva laka sammayta bihi nafsaka, av anzaltahu fi kitabika, av 'allamtahu ahadan min xolqika, "
           "avista'sarta bihi fi 'ilmil g'oybi 'indak, an taj'alal Qur'ana robi'a qolbi, va nura sodri, va jala'a huzni, va zahaba hammi.")
RABI_UZ = ("Allohim, men Sening bandangman, bandangning o'g'liman, cho'ringning o'g'liman. Peshonam Sening qo'lingda, hukming menda "
           "o'tuvchi, qazoing men haqimda adolatlidir. O'zingni atagan yoki Kitobingda nozil qilgan yoki maxluqotingdan biriga o'rgatgan "
           "yoki huzuringdagi g'ayb ilmida saqlab qo'ygan har bir isming bilan so'raymanki, Qur'onni qalbimning bahori, ko'ksimning nuri, "
           "qayg'uimning ketishi va tashvishimning yo'qolishi qil.")
SALOVAT_TR = "Allohumma solli va sallim va barik 'ala nabiyyina Muhammad."
SALOVAT_UZ = "Allohim, Payg'ambarimiz Muhammadga salovat, salom va baraka yo'lla."
TAHLIL_FIX = [("لَا إلَه إلّا اللهُ", "لَا إِلَهَ إِلَّا اللَّهُ"), ("شَيْءِ قَدِيرِ", "شَيْءٍ قَدِيرٌ")]
KURSI_NOTE = "Tongda o'qigan kishi kechgacha, kechqurun o'qigan tonggacha jinlardan himoyada bo'ladi."

E = []


def add(**kw):
    E.append(kw)


# ================= TONG =================
add(id="tong_kursi", cat="tong", title="Oyatal kursi", ayah="2:255", tr=KURSI_TR, src="Nasoiy, Hokim", note=KURSI_NOTE)
add(id="tong_muavvizat", cat="tong", title="Ixlos, Falaq va Nos", ayah="112:1-114:6", tr=MUAVVIZAT_TR, count=3,
    src="Abu Dovud, Termiziy", note="Tong va kechda uch martadan o'qish hamma narsadan kifoya qiladi.")
add(id="tong_asbahna", cat="tong", title="Asbahna va asbahal mulku lillah", row=4, src="Muslim",
    tr="Asbahna va asbahal mulku lillah, valhamdu lillah. La ilaha illallohu vahdahu la sharika lah, lahul mulku va lahul hamd, "
       "va huva 'ala kulli shay'in qodir. Robbi as'aluka xoyro ma fi hazal yavmi va xoyro ma ba'dah, va a'uzu bika min sharri ma fi "
       "hazal yavmi va sharri ma ba'dah. Robbi a'uzu bika minal kasali va su'il kibar. Robbi a'uzu bika min 'azabin fin-nari va 'azabin fil qobr.",
    uz="Tongga yetdik, mulk ham Allohniki bo'lib tongga yetdi. Hamd Allohgadir. Yolg'iz Allohdan o'zga iloh yo'q, Uning sherigi yo'q. "
       "Mulk ham, hamd ham Unikidir va U har narsaga qodirdir. Robbim, Sendan shu kunning yaxshiligini va undan keyingisining yaxshiligini "
       "so'rayman, shu kunning yomonligidan va undan keyingisining yomonligidan panoh so'rayman. Robbim, dangasalikdan va qarilikning "
       "yomonligidan panoh so'rayman. Robbim, do'zaxdagi azobdan va qabrdagi azobdan panoh so'rayman.")
add(id="tong_sayyid", cat="tong", title="Sayyidul istig'for", row=5, src="Buxoriy", tr=SAYYID_TR, uz=SAYYID_UZ,
    note="Kim bunga ishonib tongda aytsa va kech kirmasdan vafot etsa, jannat ahlidandir.")
add(id="tong_roziytu", cat="tong", title="Roziytu billahi robba", row=6, count=3, src="Abu Dovud, Ahmad",
    tr="Roziytu billahi robba, va bil islami dina, va bi Muhammadin sollallohu 'alayhi va sallama nabiyya.",
    uz="Allohni Robb deb, Islomni din deb va Muhammad sollallohu alayhi vasallamni Payg'ambar deb rozi bo'ldim.")
add(id="tong_ushhiduk", cat="tong", title="Allohni guvoh qilish", row=7, count=4, src="Abu Dovud",
    tr="Allohumma inni asbahtu ushhiduka va ushhidu hamalata 'arshika va mala'ikataka va jami'a xolqika annaka antallohu la ilaha "
       "illa anta vahdaka la sharika lak, va anna Muhammadan 'abduka va rosuluk.",
    uz="Allohim, men tongga yetdim. Seni, Arshingni ko'taruvchilarni, farishtalaringni va barcha maxluqotingni guvoh qilamanki, "
       "albatta Sen Allohsan, Sendan o'zga iloh yo'q, yolg'izsan, sheriging yo'q va Muhammad Sening bandang va Rasulingdir.")
add(id="tong_nimat", cat="tong", title="Ne'mat uchun shukr", row=8, src="Abu Dovud",
    tr="Allohumma ma asbaha bi min ni'matin av bi ahadin min xolqika fa minka vahdaka la sharika lak, fa lakal hamdu va lakash-shukr.",
    uz="Allohim, menda yoki maxluqotingdan biror kishida tongda bo'lgan har bir ne'mat faqat yolg'iz Sendandir, sheriging yo'q. "
       "Hamd ham, shukr ham Sengadir.",
    note="Kim buni tongda aytsa, o'sha kunning shukrini ado etgan bo'ladi.")
add(id="tong_hasbiy", cat="tong", title="Hasbiyallohu", row=9, count=7, src="Abu Dovud",
    tr="Hasbiyallohu la ilaha illa huva, 'alayhi tavakkaltu va huva robbul 'arshil 'aziym.",
    uz="Menga Alloh kifoya. Undan o'zga iloh yo'q. Unga tavakkal qildim. U ulug' Arshning Robbidir.")
add(id="tong_bismillah", cat="tong", title="Hech narsa zarar bermaydi", row=10, count=3, src="Abu Dovud, Termiziy",
    tr="Bismillahillazi la yazurru ma'asmihi shay'un fil arzi va la fis-sama'i va huvas-sami'ul 'aliym.",
    uz="Ismi bilan yerda ham, osmonda ham hech narsa zarar bera olmaydigan Allohning nomi bilan. U eshituvchi va biluvchidir.")
add(id="tong_bika", cat="tong", title="Allohumma bika asbahna", row=11, src="Termiziy",
    tr="Allohumma bika asbahna va bika amsayna, va bika nahya va bika namutu va ilaykan-nushur.",
    uz="Allohim, Sening izning bilan tongga yetdik, Sening izning bilan kechga yetdik. Sening izning bilan yashaymiz va o'lamiz. "
       "Qayta tirilish ham Sening huzuringgadir.")
add(id="tong_fitra", cat="tong", title="Islom fitratida", row=12, src="Ahmad",
    tr="Asbahna 'ala fitratil islam, va 'ala kalimatil ixlos, va 'ala dini nabiyyina Muhammadin sollallohu 'alayhi va sallam, "
       "va 'ala millati abina Ibrohima hanifan muslima, va ma kana minal mushrikin.",
    uz="Islom fitratida, ixlos kalimasida, Payg'ambarimiz Muhammad sollallohu alayhi vasallamning dinida va otamiz Ibrohimning haq "
       "yo'ldagi musulmon millatida tongga yetdik. U mushriklardan bo'lmagan edi.")
add(id="tong_subhan_adad", cat="tong", title="Maxluqoti soni qadar tasbeh", row=13, count=3, src="Muslim",
    tr="Subhanallohi va bihamdihi 'adada xolqihi, va rizo nafsihi, va zinata 'arshihi, va midada kalimatih.",
    uz="Allohni maxluqotining soni qadar, O'zi rozi bo'ladigan qadar, Arshining vazni qadar va so'zlarining siyohi qadar hamd bilan "
       "poklab yod etaman.")
add(id="tong_afiyat", cat="tong", title="Badanga salomatlik", row=14, count=3, src="Abu Dovud",
    tr="Allohumma 'afini fi badani, Allohumma 'afini fi sam'i, Allohumma 'afini fi basori, la ilaha illa ant.",
    uz="Allohim, badanimga salomatlik ber. Allohim, quloqlarimga salomatlik ber. Allohim, ko'zlarimga salomatlik ber. Sendan o'zga iloh yo'q.")
add(id="tong_kufr", cat="tong", title="Kufr va faqirlikdan panoh", row=15, count=3, src="Abu Dovud",
    tr="Allohumma inni a'uzu bika minal kufri val faqr, va a'uzu bika min 'azabil qobr, la ilaha illa ant.",
    uz="Allohim, kufrdan va faqirlikdan Sening panohingga qochaman, qabr azobidan Sening panohingga qochaman. Sendan o'zga iloh yo'q.")
add(id="tong_afv", cat="tong", title="Afv va ofiyat so'rash", row=16, src="Abu Dovud, Ibn Moja",
    tr="Allohumma inni as'alukal 'afva val 'afiyata fid-dunya val axiroh. Allohumma inni as'alukal 'afva val 'afiyata fi dini va "
       "dunyaya va ahli va mali. Allohummastur 'avroti va amin rav'ati. Allohummahfazni min bayni yadayya va min xolfi va 'an yamini "
       "va 'an shimali va min favqi, va a'uzu bi 'azomatika an ug'tala min tahti.",
    uz="Allohim, Sendan dunyo va oxiratda afv va ofiyat so'rayman. Allohim, dinimda, dunyomda, ahlimda va molimda afv va ofiyat "
       "so'rayman. Allohim, aybimni yashir, qo'rquvlarimdan omonlikda qil. Allohim, meni oldimdan, ortimdan, o'ngimdan, chapimdan va "
       "tepamdan himoya qil. Ostimdan halok qilinishimdan ulug'liging bilan panoh so'rayman.")
add(id="tong_yahayyu", cat="tong", title="Ya Hayyu ya Qoyyum", row=17, src="Hokim, Nasoiy",
    tr="Ya Hayyu ya Qoyyum, bi rohmatika astag'is, aslih li sha'ni kullahu va la takilni ila nafsi torfata 'ayn.",
    uz="Ey Tirik, ey Qoyyum! Rahmating bilan yordam so'rayman. Barcha ishlarimni isloh qil va meni ko'z ochib-yumguncha ham o'z "
       "nafsimga topshirib qo'yma.")
add(id="tong_alimal", cat="tong", title="Nafs va shayton yomonligidan", row=19, src="Abu Dovud, Termiziy",
    tr="Allohumma 'alimal g'oybi vash-shahadati, fatiros-samavati val arz, robba kulli shay'in va malikah. Ashhadu an la ilaha illa ant. "
       "A'uzu bika min sharri nafsi va min sharrish-shaytoni va shirkih, va an aqtarifa 'ala nafsi su'an av ajurrohu ila muslim.",
    uz="Allohim, ey g'aybni ham, ko'rinib turganni ham biluvchi, osmonlar va yerni yaratuvchi, har narsaning Robbi va Egasi! "
       "Sendan o'zga iloh yo'q deb guvohlik beraman. Nafsimning yomonligidan, shaytonning yomonligi va shirkidan, o'zimga biror "
       "yomonlik qilishimdan yoki uni biror musulmonga yetkazishimdan Sening panohingga qochaman.")
add(id="tong_salovat", cat="tong", title="Payg'ambarimizga salovat", row=21, count=10, src="Tabaroniy",
    tr=SALOVAT_TR, uz=SALOVAT_UZ)
add(id="tong_tahlil", cat="tong", title="La ilaha illallohu vahdahu", row=28, count=100, fix=TAHLIL_FIX, src="Buxoriy, Muslim",
    tr=TAHLIL_TR, uz=TAHLIL_UZ,
    note="Kuniga yuz marta aytgan kishiga o'nta qul ozod qilgan savobi beriladi, yuzta yaxshilik yoziladi, yuzta yomonligi o'chiriladi.")
add(id="tong_subhan", cat="tong", title="Subhanallohi va bihamdih", row=29, count=100, src="Muslim",
    tr="Subhanallohi va bihamdih.", uz="Allohni hamd bilan poklab yod etaman.",
    note="Kim tongda va kechda yuz martadan aytsa, qiyomat kuni undan afzalroq narsa bilan hech kim kelmaydi, faqat shuncha yoki "
         "undan ko'p aytgan kishi bundan mustasno.")
add(id="tong_istigfor", cat="tong", title="Astag'firulloha va atubu ilayh", row=30, count=100, src="Buxoriy, Muslim",
    tr="Astag'firulloha va atubu ilayh.", uz="Allohdan mag'firat so'rayman va Unga tavba qilaman.")

# ================= KECH =================
add(id="kech_kursi", cat="kech", title="Oyatal kursi", ayah="2:255", tr=KURSI_TR, src="Nasoiy, Hokim", note=KURSI_NOTE)
add(id="kech_baqara", cat="kech", title="Baqara surasining oxiri", ayah="2:285-286", tr=BAQARA_END_TR, src="Buxoriy, Muslim",
    note="Kim kechasi bu ikki oyatni o'qisa, unga kifoya qiladi.")
add(id="kech_muavvizat", cat="kech", title="Ixlos, Falaq va Nos", ayah="112:1-114:6", tr=MUAVVIZAT_TR, count=3,
    src="Abu Dovud, Termiziy", note="Tong va kechda uch martadan o'qish hamma narsadan kifoya qiladi.")
add(id="kech_amsayna", cat="kech", title="Amsayna va amsal mulku lillah", row=36, src="Muslim",
    tr="Amsayna va amsal mulku lillah, valhamdu lillah. La ilaha illallohu vahdahu la sharika lah, lahul mulku va lahul hamd, "
       "va huva 'ala kulli shay'in qodir. Robbi as'aluka xoyro ma fi hazihil laylati va xoyro ma ba'daha, va a'uzu bika min sharri "
       "ma fi hazihil laylati va sharri ma ba'daha. Robbi a'uzu bika minal kasali va su'il kibar. Robbi a'uzu bika min 'azabin fin-nari "
       "va 'azabin fil qobr.",
    uz="Kechga yetdik, mulk ham Allohniki bo'lib kechga yetdi. Hamd Allohgadir. Yolg'iz Allohdan o'zga iloh yo'q, Uning sherigi yo'q. "
       "Mulk ham, hamd ham Unikidir va U har narsaga qodirdir. Robbim, Sendan shu kechaning yaxshiligini va undan keyingisining "
       "yaxshiligini so'rayman, shu kechaning yomonligidan va undan keyingisining yomonligidan panoh so'rayman. Robbim, dangasalikdan "
       "va qarilikning yomonligidan panoh so'rayman. Robbim, do'zaxdagi azobdan va qabrdagi azobdan panoh so'rayman.")
add(id="kech_sayyid", cat="kech", title="Sayyidul istig'for", row=37, src="Buxoriy", tr=SAYYID_TR, uz=SAYYID_UZ,
    note="Kim bunga ishonib kechqurun aytsa va tong otmasdan vafot etsa, jannat ahlidandir.")
add(id="kech_roziytu", cat="kech", title="Roziytu billahi robba", row=38, count=3, src="Abu Dovud, Ahmad",
    tr="Roziytu billahi robba, va bil islami dina, va bi Muhammadin sollallohu 'alayhi va sallama nabiyya.",
    uz="Allohni Robb deb, Islomni din deb va Muhammad sollallohu alayhi vasallamni Payg'ambar deb rozi bo'ldim.")
add(id="kech_ushhiduk", cat="kech", title="Allohni guvoh qilish", row=39, count=4, src="Abu Dovud",
    tr="Allohumma inni amsaytu ushhiduka va ushhidu hamalata 'arshika va mala'ikataka va jami'a xolqika annaka antallohu la ilaha "
       "illa anta vahdaka la sharika lak, va anna Muhammadan 'abduka va rosuluk.",
    uz="Allohim, men kechga yetdim. Seni, Arshingni ko'taruvchilarni, farishtalaringni va barcha maxluqotingni guvoh qilamanki, "
       "albatta Sen Allohsan, Sendan o'zga iloh yo'q, yolg'izsan, sheriging yo'q va Muhammad Sening bandang va Rasulingdir.")
add(id="kech_nimat", cat="kech", title="Ne'mat uchun shukr", row=40, src="Abu Dovud",
    tr="Allohumma ma amsa bi min ni'matin av bi ahadin min xolqika fa minka vahdaka la sharika lak, fa lakal hamdu va lakash-shukr.",
    uz="Allohim, menda yoki maxluqotingdan biror kishida kechqurun bo'lgan har bir ne'mat faqat yolg'iz Sendandir, sheriging yo'q. "
       "Hamd ham, shukr ham Sengadir.",
    note="Kim buni kechqurun aytsa, o'sha kechaning shukrini ado etgan bo'ladi.")
add(id="kech_hasbiy", cat="kech", title="Hasbiyallohu", row=41, count=7, src="Abu Dovud",
    tr="Hasbiyallohu la ilaha illa huva, 'alayhi tavakkaltu va huva robbul 'arshil 'aziym.",
    uz="Menga Alloh kifoya. Undan o'zga iloh yo'q. Unga tavakkal qildim. U ulug' Arshning Robbidir.")
add(id="kech_bismillah", cat="kech", title="Hech narsa zarar bermaydi", row=42, count=3, src="Abu Dovud, Termiziy",
    tr="Bismillahillazi la yazurru ma'asmihi shay'un fil arzi va la fis-sama'i va huvas-sami'ul 'aliym.",
    uz="Ismi bilan yerda ham, osmonda ham hech narsa zarar bera olmaydigan Allohning nomi bilan. U eshituvchi va biluvchidir.")
add(id="kech_bika", cat="kech", title="Allohumma bika amsayna", row=43, src="Termiziy",
    tr="Allohumma bika amsayna va bika asbahna, va bika nahya va bika namutu va ilaykal masir.",
    uz="Allohim, Sening izning bilan kechga yetdik, Sening izning bilan tongga yetdik. Sening izning bilan yashaymiz va o'lamiz. "
       "Qaytish ham Sengadir.")
add(id="kech_fitra", cat="kech", title="Islom fitratida", row=44, src="Ahmad",
    tr="Amsayna 'ala fitratil islam, va 'ala kalimatil ixlos, va 'ala dini nabiyyina Muhammadin sollallohu 'alayhi va sallam, "
       "va 'ala millati abina Ibrohima hanifan muslima, va ma kana minal mushrikin.",
    uz="Islom fitratida, ixlos kalimasida, Payg'ambarimiz Muhammad sollallohu alayhi vasallamning dinida va otamiz Ibrohimning haq "
       "yo'ldagi musulmon millatida kechga yetdik. U mushriklardan bo'lmagan edi.")
add(id="kech_subhan_adad", cat="kech", title="Maxluqoti soni qadar tasbeh", row=45, count=3, src="Muslim",
    tr="Subhanallohi va bihamdihi 'adada xolqihi, va rizo nafsihi, va zinata 'arshihi, va midada kalimatih.",
    uz="Allohni maxluqotining soni qadar, O'zi rozi bo'ladigan qadar, Arshining vazni qadar va so'zlarining siyohi qadar hamd bilan "
       "poklab yod etaman.")
add(id="kech_afiyat", cat="kech", title="Badanga salomatlik", row=46, count=3, src="Abu Dovud",
    tr="Allohumma 'afini fi badani, Allohumma 'afini fi sam'i, Allohumma 'afini fi basori, la ilaha illa ant.",
    uz="Allohim, badanimga salomatlik ber. Allohim, quloqlarimga salomatlik ber. Allohim, ko'zlarimga salomatlik ber. Sendan o'zga iloh yo'q.")
add(id="kech_afv", cat="kech", title="Afv va ofiyat so'rash", row=48, src="Abu Dovud, Ibn Moja",
    tr="Allohumma inni as'alukal 'afva val 'afiyata fid-dunya val axiroh. Allohumma inni as'alukal 'afva val 'afiyata fi dini va "
       "dunyaya va ahli va mali. Allohummastur 'avroti va amin rav'ati. Allohummahfazni min bayni yadayya va min xolfi va 'an yamini "
       "va 'an shimali va min favqi, va a'uzu bi 'azomatika an ug'tala min tahti.",
    uz="Allohim, Sendan dunyo va oxiratda afv va ofiyat so'rayman. Allohim, dinimda, dunyomda, ahlimda va molimda afv va ofiyat "
       "so'rayman. Allohim, aybimni yashir, qo'rquvlarimdan omonlikda qil. Allohim, meni oldimdan, ortimdan, o'ngimdan, chapimdan va "
       "tepamdan himoya qil. Ostimdan halok qilinishimdan ulug'liging bilan panoh so'rayman.")
add(id="kech_yahayyu", cat="kech", title="Ya Hayyu ya Qoyyum", row=49, src="Hokim, Nasoiy",
    tr="Ya Hayyu ya Qoyyum, bi rohmatika astag'is, aslih li sha'ni kullahu va la takilni ila nafsi torfata 'ayn.",
    uz="Ey Tirik, ey Qoyyum! Rahmating bilan yordam so'rayman. Barcha ishlarimni isloh qil va meni ko'z ochib-yumguncha ham o'z "
       "nafsimga topshirib qo'yma.")
add(id="kech_alimal", cat="kech", title="Nafs va shayton yomonligidan", row=51, src="Abu Dovud, Termiziy",
    tr="Allohumma 'alimal g'oybi vash-shahadati, fatiros-samavati val arz, robba kulli shay'in va malikah. Ashhadu an la ilaha illa ant. "
       "A'uzu bika min sharri nafsi va min sharrish-shaytoni va shirkih, va an aqtarifa 'ala nafsi su'an av ajurrohu ila muslim.",
    uz="Allohim, ey g'aybni ham, ko'rinib turganni ham biluvchi, osmonlar va yerni yaratuvchi, har narsaning Robbi va Egasi! "
       "Sendan o'zga iloh yo'q deb guvohlik beraman. Nafsimning yomonligidan, shaytonning yomonligi va shirkidan, o'zimga biror "
       "yomonlik qilishimdan yoki uni biror musulmonga yetkazishimdan Sening panohingga qochaman.")
add(id="kech_kalimat", cat="kech", title="Allohning mukammal kalimalari bilan", row=52, count=3, src="Muslim",
    tr="A'uzu bi kalimatillahit-tammati min sharri ma xolaq.",
    uz="Allohning mukammal kalimalari bilan U yaratgan narsalarning yomonligidan panoh so'rayman.")
add(id="kech_salovat", cat="kech", title="Payg'ambarimizga salovat", row=53, count=10, src="Tabaroniy",
    tr=SALOVAT_TR, uz=SALOVAT_UZ)
add(id="kech_subhan", cat="kech", title="Subhanallohi va bihamdih", row=60, count=100, src="Muslim",
    tr="Subhanallohi va bihamdih.", uz="Allohni hamd bilan poklab yod etaman.")

# ================= NAMOZDA =================
add(id="namoz_azon", cat="namoz", title="Azondan keyingi duo", row=85, cut=("اللَّهُمَّ رَبَّ", "الْمِيعَادَ"),
    src="Buxoriy; oxirgi jumla — Bayhaqiy",
    tr="Allohumma robba hazihid-da'vatit-tammati vas-solatil qo'imah, ati Muhammadanil vasilata val fazilah, vab'ashu maqomam-mahmudanillazi "
       "va'adtah, innaka la tuxliful mi'ad.",
    uz="Allohim, ey ushbu mukammal da'vatning va qoim bo'ladigan namozning Robbi! Muhammadga vasila va fazilatni ber, Sen va'da "
       "qilgan maqtovli maqomga uni yetkaz. Albatta, Sen va'dangga xilof qilmaysan.",
    note="Kim azonni eshitgach buni aytsa, qiyomat kuni unga shafoat vojib bo'ladi.")
add(id="namoz_sano", cat="namoz", title="Sano (Subhanaka)", row=88, src="Abu Dovud, Termiziy",
    tr="Subhanakallohumma va bihamdika, va tabarokasmuka, va ta'ala jadduka, va la ilaha g'oyruk.",
    uz="Allohim, Seni hamd bilan poklab yod etaman. Isming barakotlidir, ulug'liging oliydir. Sendan o'zga iloh yo'q.",
    note="Namoz boshida, takbirdan keyin o'qiladi.")
add(id="namoz_ruku", cat="namoz", title="Ruku tasbehi", row=93, cut=("سُبْحانَ", "الْعَظِيمِ"), count=3, src="Abu Dovud, Termiziy",
    tr="Subhana robbiyal 'aziym.", uz="Ulug' Robbimni poklab yod etaman.")
add(id="namoz_qavma", cat="namoz", title="Rukudan turganda", rows=[98, 99], src="Buxoriy",
    tr="Sami'allohu liman hamidah.\nRobbana va lakal hamd, hamdan kasiron toyyiban mubarakan fih.",
    uz="Alloh Unga hamd aytganni eshitdi.\nRobbimiz, hamd Sengadir: ko'p, pok va barakotli hamd.")
add(id="namoz_sajda", cat="namoz", title="Sajda tasbehi", row=101, cut=("سُبْحَانَ", "الأَعْلَى"), count=3, src="Abu Dovud, Termiziy",
    tr="Subhana robbiyal a'la.", uz="Oliy Robbimni poklab yod etaman.")
add(id="namoz_jalsa", cat="namoz", title="Ikki sajda orasida", row=108, src="Abu Dovud, Ibn Moja",
    tr="Robbig'firli, robbig'firli.", uz="Robbim, meni kechir. Robbim, meni kechir.")
add(id="namoz_tahiyyat", cat="namoz", title="Tashahhud (At-tahiyyat)", row=112, src="Buxoriy, Muslim",
    tr="At-tahiyyatu lillahi vas-solavatu vat-toyyibat. As-salamu 'alayka ayyuhan-nabiyyu va rohmatullohi va barokatuh. "
       "As-salamu 'alayna va 'ala 'ibadillahis-solihin. Ashhadu an la ilaha illalloh, va ashhadu anna Muhammadan 'abduhu va rosuluh.",
    uz="Barcha tahiyyalar, namozlar va pok so'zlar Alloh uchundir. Ey Payg'ambar, sizga salom, Allohning rahmati va barakotlari "
       "bo'lsin. Bizga va Allohning solih bandalariga salom bo'lsin. Allohdan o'zga iloh yo'q deb guvohlik beraman va Muhammad "
       "Uning bandasi va Rasuli deb guvohlik beraman.")
add(id="namoz_salovat", cat="namoz", title="Salovoti Ibrohimiya", row=113, src="Buxoriy",
    tr="Allohumma solli 'ala Muhammadin va 'ala ali Muhammad, kama sollayta 'ala Ibrohima va 'ala ali Ibrohim, innaka hamidum-majid. "
       "Allohumma barik 'ala Muhammadin va 'ala ali Muhammad, kama barokta 'ala Ibrohima va 'ala ali Ibrohim, innaka hamidum-majid.",
    uz="Allohim, Ibrohimga va Ibrohimning oilasiga rahmat yog'dirganingdek, Muhammadga va Muhammadning oilasiga ham rahmat "
       "yog'dir. Albatta, Sen maqtovga loyiq va ulug'san. Allohim, Ibrohimga va Ibrohimning oilasiga baraka berganingdek, Muhammadga "
       "va Muhammadning oilasiga ham baraka ber. Albatta, Sen maqtovga loyiq va ulug'san.")
add(id="namoz_zolamtu", cat="namoz", title="Salomdan oldingi duo", row=117, src="Buxoriy, Muslim",
    tr="Allohumma inni zolamtu nafsi zulman kasiro, va la yag'firuz-zunuba illa ant, fag'firli mag'firatam-min 'indika varhamni, "
       "innaka antal g'afurur-rohim.",
    uz="Allohim, men o'zimga ko'p zulm qildim. Gunohlarni faqat Sen kechirasan. O'z huzuringdan meni kechir va menga rahm qil. "
       "Albatta, Sen kechiruvchi va rahmlisan.")
add(id="namoz_qunut", cat="namoz", title="Qunut duosi (vitr)",
    ar="اللَّهُمَّ إِنَّا نَسْتَعِينُكَ وَنَسْتَغْفِرُكَ وَنُؤْمِنُ بِكَ وَنَتَوَكَّلُ عَلَيْكَ وَنُثْنِي عَلَيْكَ الْخَيْرَ كُلَّهُ، نَشْكُرُكَ وَلَا نَكْفُرُكَ، "
       "وَنَخْلَعُ وَنَتْرُكُ مَنْ يَفْجُرُكَ. اللَّهُمَّ إِيَّاكَ نَعْبُدُ وَلَكَ نُصَلِّي وَنَسْجُدُ، وَإِلَيْكَ نَسْعَى وَنَحْفِدُ، نَرْجُو رَحْمَتَكَ "
       "وَنَخْشَى عَذَابَكَ، إِنَّ عَذَابَكَ بِالْكُفَّارِ مُلْحِقٌ",
    src="Hanafiy mazhabida vitr namozida o'qiladi (Ibn Abu Shayba, Bayhaqiy rivoyatlari)",
    tr="Allohumma inna nasta'inuka va nastag'firuka va nu'minu bika va natavakkalu 'alayka va nusni 'alaykal xoyro kullahu, "
       "nashkuruka va la nakfuruka, va naxla'u va natruku may-yafjuruk. Allohumma iyyaka na'budu va laka nusolli va nasjudu, "
       "va ilayka nas'a va nahfidu, narju rohmataka va naxsha 'azabaka, inna 'azabaka bil kuffari mulhiq.",
    uz="Allohim, albatta biz Sendan yordam so'raymiz, Sendan mag'firat so'raymiz, Senga iymon keltiramiz, Senga tavakkal qilamiz "
       "va Senga barcha yaxshiliklar bilan sano aytamiz. Senga shukr qilamiz, noshukrlik qilmaymiz. Senga itoatsizlik qilgan "
       "kimsani tark etamiz va undan ajralamiz. Allohim, faqat Senga ibodat qilamiz, Sen uchun namoz o'qiymiz va sajda qilamiz. "
       "Senga intilamiz va Senga xizmatga shoshilamiz. Rahmatingdan umid qilamiz va azobingdan qo'rqamiz. Albatta, Sening azobing "
       "kofirlarga yetguvchidir.")
add(id="namoz_qunut2", cat="namoz", title="Qunut: Allohummahdiniy", row=152, src="Abu Dovud, Termiziy, Nasoiy",
    tr="Allohummahdini fiman hadayt, va 'afini fiman 'afayt, va tavallani fiman tavallayt, va barik li fima a'toyt, va qini sharro "
       "ma qozoyt, fa innaka taqzi va la yuqzo 'alayk, innahu la yazillu man valayt, va la ya'izzu man 'adayt, tabarokta robbana va ta'alayt.",
    uz="Allohim, hidoyat berganlaring qatorida menga ham hidoyat ber, ofiyat berganlaring qatorida menga ham ofiyat ber, do'st "
       "tutganlaring qatorida meni ham do'st tut, bergan narsalaringga baraka ber va hukm qilgan narsangning yomonligidan saqla. "
       "Albatta, Sen hukm qilasan, Senga hukm qilinmaydi. Sen do'st tutgan kishi xor bo'lmaydi, Sen dushman tutgan kishi aziz "
       "bo'lmaydi. Robbimiz, Sen barakotli va oliysan.")
add(id="namoz_istixora", cat="namoz", title="Istixora duosi", row=134, cut=("اللَّهُمَّ إِنِّي أَسْتَخِيرُكَ", "ثُمَّ أَرْضِنِي بِهِ"),
    fix=[("- وَيُسَمِّي حَاجَتَهُ - ", ""), ("– أَوْ قَالَ: عَاجِلِهِ وَآجِلِهِ - ", ""), ("– أَوْ قَالَ: عَاجِلِهِ وَآجِلِهِ – ", ""),
         ("ثمَّ بَارِكْ", "ثُمَّ بَارِكْ")],
    src="Buxoriy",
    tr="Allohumma inni astaxiruka bi 'ilmika, va astaqdiruka bi qudratika, va as'aluka min fazlikal 'aziym, fa innaka taqdiru va "
       "la aqdiru, va ta'lamu va la a'lamu, va anta 'allamul g'uyub. Allohumma in kunta ta'lamu anna hazal amro xoyrun li fi dini "
       "va ma'ashi va 'aqibati amri, faqdurhu li va yassirhu li, summa barik li fih. Va in kunta ta'lamu anna hazal amro sharrun li "
       "fi dini va ma'ashi va 'aqibati amri, fasrifhu 'anni vasrifni 'anhu, vaqdur liyal xoyro haysu kana, summa arzini bih.",
    uz="Allohim, ilming bilan Sendan yaxshisini tanlashni so'rayman, qudrating bilan Sendan kuch so'rayman va ulug' fazlingdan "
       "so'rayman. Albatta, Sen qodirsan, men qodir emasman. Sen bilasan, men bilmayman. Sen g'aybni yaxshi biluvchisan. Allohim, "
       "agar bu ish dinimda, hayotimda va ishimning oqibatida men uchun yaxshi ekanini bilsang, uni menga nasib et, oson qil va "
       "menga barakali qil. Agar bu ish dinimda, hayotimda va ishimning oqibatida men uchun yomon ekanini bilsang, uni mendan, "
       "meni undan uzoqlashtir. Qayerda bo'lsa ham menga yaxshilikni nasib et va meni undan rozi qil.",
    note="Ikki rakat nafl namozdan keyin o'qiladi. \"Hazal amro\" deganda ko'nglidagi ishni niyat qiladi.")

# ================= NAMOZDAN KEYIN =================
add(id="nk_istigfor", cat="namozdan", title="Salomdan keyin", row=126, fix=[("(ثَلاَثَاً)", "،")], src="Muslim",
    tr="Astag'firulloh (3 marta). Allohumma antas-salamu va minkas-salam, tabarokta ya zal jalali val ikrom.",
    uz="Allohdan mag'firat so'rayman (3 marta). Allohim, Sen Salomsan, tinchlik Sendandir. Ey ulug'lik va ikrom egasi, Sen barakotlisan.")
add(id="nk_tahlil", cat="namozdan", title="Sen bergan narsani to'suvchi yo'q", row=127, fix=[("[ثلاثاً]", "")], src="Buxoriy, Muslim",
    tr=TAHLIL_TR + " Allohumma la mani'a lima a'toyta, va la mu'tiya lima mana'ta, va la yanfa'u zal jaddi minkal jadd.",
    uz=TAHLIL_UZ + " Allohim, Sen bergan narsani to'suvchi yo'q, Sen to'sgan narsani beruvchi yo'q. Boylik egasiga Sening "
       "huzuringda boyligi foyda bermaydi.")
add(id="nk_tasbih", cat="namozdan", title="Tasbeh: 33 martadan", row=129, fix=[("(ثلاثاً وثلاثين)", "،")], count=33, src="Muslim",
    tr="Subhanalloh, valhamdu lillah, vallohu akbar (33 martadan). " + TAHLIL_TR,
    uz="Alloh pokdir, hamd Allohgadir, Alloh buyukdir (33 martadan). " + TAHLIL_UZ,
    note="So'ng \"La ilaha illallohu vahdahu...\" bilan yuzga yetkaziladi. Dengiz ko'pigicha bo'lsa ham xatolari kechiriladi.")
add(id="nk_kursi", cat="namozdan", title="Oyatal kursi", ayah="2:255", tr=KURSI_TR, src="Nasoiy",
    note="Kim har farz namozdan keyin Oyatal kursini o'qisa, uni jannatga kirishdan faqat o'lim to'sib turadi.")
add(id="nk_muavvizat", cat="namozdan", title="Ixlos, Falaq va Nos", ayah="112:1-114:6", tr=MUAVVIZAT_TR, src="Abu Dovud",
    note="Har namozdan keyin bir martadan o'qiladi.")
add(id="nk_ain", cat="namozdan", title="Zikr va shukrga yordam", row=119, src="Abu Dovud, Nasoiy",
    tr="Allohumma a'inni 'ala zikrika va shukrika va husni 'ibadatik.",
    uz="Allohim, Seni zikr qilishimga, Senga shukr qilishimga va Senga chiroyli ibodat qilishimga yordam ber.",
    note="Payg'ambarimiz Muozga buni har namozdan keyin tark etmaslikni vasiyat qilganlar.")
add(id="nk_ilm", cat="namozdan", title="Bomdoddan keyin", row=133, cut=("اللَّهُمَّ إِنِّي", "مُتَقَبَّلاً"), src="Ibn Moja",
    tr="Allohumma inni as'aluka 'ilman nafi'a, va rizqon toyyiba, va 'amalan mutaqobbala.",
    uz="Allohim, Sendan foydali ilm, pok rizq va qabul bo'ladigan amal so'rayman.")

# ================= QUR'ONDAGI DUOLAR =================
Q = [
    ("2:201", "Dunyo va oxirat yaxshiligi", "Robbana atina fid-dunya hasanatan va fil axiroti hasanatan va qina 'azaban-nar.",
     "Payg'ambarimiz eng ko'p qiladigan duo (Buxoriy, Muslim)."),
    ("2:127", "Amalimizni qabul qil", "Robbana taqobbal minna innaka antas-sami'ul 'aliym.", ""),
    ("2:128", "Tavbamizni qabul qil", "Robbana vaj'alna muslimayni laka va min zurriyyatina ummatam-muslimatal lak, va arina manasikana "
     "va tub 'alayna, innaka antat-tavvabur-rohim.", ""),
    ("2:250", "Sabr va g'alaba so'rash", "Robbana afrig' 'alayna sobron va sabbit aqdamana vansurna 'alal qovmil kafirin.", ""),
    ("2:286", "Bizga og'ir yuk yuklama", "Robbana la tu'axizna in nasina av axto'na. Robbana va la tahmil 'alayna isron kama hamaltahu "
     "'alallazina min qoblina. Robbana va la tuhammilna ma la toqota lana bih. Va'fu 'anna, vag'fir lana, varhamna. Anta mavlana "
     "fansurna 'alal qovmil kafirin.", ""),
    ("3:8", "Qalbimizni og'dirma", "Robbana la tuzig' qulubana ba'da iz hadaytana va hab lana mil-ladunka rohmah, innaka antal vahhab.", ""),
    ("3:16", "Iymonimiz uchun mag'firat", "Robbana innana amanna fag'fir lana zunubana va qina 'azaban-nar.", ""),
    ("3:38", "Solih farzand so'rash", "Robbi hab li mil-ladunka zurriyyatan toyyibah, innaka sami'ud-du'a.", "Zakariyo alayhissalom duosi."),
    ("3:53", "Guvohlar qatorida yoz", "Robbana amanna bima anzalta vattaba'nar-rosula faktubna ma'ash-shahidin.", ""),
    ("3:147", "Gunoh va isrofimizni kechir", "Robbanag'fir lana zunubana va isrofana fi amrina va sabbit aqdamana vansurna 'alal qovmil kafirin.", ""),
    ("3:173", "Hasbunalloh", "Hasbunallohu va ni'mal vakil.", "Ibrohim alayhissalom olovga tashlanganda shu so'zni aytgan (Buxoriy)."),
    ("3:191-194", "Tafakkur qiluvchilar duosi", "", ""),
    ("7:23", "Odam alayhissalom duosi", "Robbana zolamna anfusana va in lam tag'fir lana va tarhamna lanakunanna minal xosirin.", ""),
    ("7:126", "Sabr va musulmon holda vafot", "Robbana afrig' 'alayna sobron va tavaffana muslimin.", ""),
    ("10:85-86", "Zolimlardan najot", "Robbana la taj'alna fitnatal lil qovmiz-zolimin. Va najjina bi rohmatika minal qovmil kafirin.", ""),
    ("11:47", "Nuh alayhissalom tavbasi", "Robbi inni a'uzu bika an as'alaka ma laysa li bihi 'ilm, va illa tag'fir li va tarhamni akum minal xosirin.", ""),
    ("12:101", "Musulmon holda vafot", "Tavaffani muslimav-va alhiqni bis-solihin.", "Yusuf alayhissalom duosi."),
    ("14:40-41", "Namozni qoim qiluvchi qil", "Robbij'alni muqimas-solati va min zurriyyati, robbana va taqobbal du'a. Robbanag'fir li va "
     "li validayya va lil mu'minina yavma yaqumul hisab.", "Ibrohim alayhissalom duosi."),
    ("17:24", "Ota-ona haqqiga duo", "Robbirhamhuma kama robbayani sog'iro.", ""),
    ("17:80", "Sidq bilan kirish va chiqish", "Robbi adxilni mudxola sidqin va axrijni muxroja sidqin vaj'al li mil-ladunka sultonan nasiro.", ""),
    ("18:10", "Rahmat va to'g'ri yo'l", "Robbana atina mil-ladunka rohmatan va hayyi' lana min amrina rashada.", "G'or egalarining duosi."),
    ("20:25-28", "Ko'ksimni keng qil", "Robbishroh li sadri. Va yassir li amri. Vahlul 'uqdatam-mil-lisani. Yafqohu qovli.", "Muso alayhissalom duosi."),
    ("20:114", "Ilmimni ziyoda qil", "Robbi zidni 'ilma.", ""),
    ("21:83", "Ayyub alayhissalom duosi", "Anni massaniyaz-zurru va anta arhamur-rohimin.", ""),
    ("21:87", "Yunus alayhissalom duosi", "La ilaha illa anta subhanaka inni kuntu minaz-zolimin.",
     "Bu duo bilan qilingan har bir musulmonning duosi ijobat bo'ladi (Termiziy)."),
    ("21:89", "Zakariyo alayhissalom duosi", "Robbi la tazarni fardan va anta xoyrul varisin.", ""),
    ("23:29", "Barakali manzil", "Robbi anzilni munzalam-mubarokan va anta xoyrul munzilin.", "Nuh alayhissalom duosi."),
    ("23:97-98", "Shaytonlar vasvasasidan panoh", "Robbi a'uzu bika min hamazatish-shayatin. Va a'uzu bika robbi ay-yahzurun.", ""),
    ("23:109", "Iymon keltirdik, kechir", "Robbana amanna fag'fir lana varhamna va anta xoyrur-rohimin.", ""),
    ("23:118", "Eng yaxshi rahm qiluvchi", "Robbig'fir varham va anta xoyrur-rohimin.", ""),
    ("25:65-66", "Jahannam azobidan panoh", "Robbanasrif 'anna 'azaba jahannam, inna 'azabaha kana g'orama. Innaha sa'at mustaqorrov-va muqoma.", ""),
    ("25:74", "Oila va farzandlar uchun", "Robbana hab lana min azvajina va zurriyyatina qurrota a'yun, vaj'alna lil muttaqina imama.", ""),
    ("26:83-85", "Ibrohim alayhissalom duosi", "Robbi hab li hukmav-va alhiqni bis-solihin. Vaj'al li lisana sidqin fil axirin. Vaj'alni "
     "miv-varosati jannatin-na'im.", ""),
    ("27:19", "Shukr qilishga muvaffaqiyat", "Robbi avzi'ni an ashkuro ni'matakallati an'amta 'alayya va 'ala validayya va an a'mala "
     "solihan tarzohu va adxilni bi rohmatika fi 'ibadikas-solihin.", "Sulaymon alayhissalom duosi."),
    ("28:16", "Muso alayhissalom tavbasi", "Robbi inni zolamtu nafsi fag'firli.", ""),
    ("28:24", "Yaxshilikka muhtojman", "Robbi inni lima anzalta ilayya min xoyrin faqir.", "Muso alayhissalom duosi."),
    ("46:15", "Shukr va solih zurriyot", "", ""),
    ("59:10", "Mo'min birodarlar uchun", "Robbanag'fir lana va li ixvaninallazina sabaquna bil iymani va la taj'al fi qulubina g'illal "
     "lillazina amanu robbana innaka ro'ufur-rohim.", ""),
    ("66:8", "Nurimizni to'liq qil", "Robbana atmim lana nurana vag'fir lana, innaka 'ala kulli shay'in qodir.", ""),
    ("71:28", "Ota-onaga va mo'minlarga mag'firat", "Robbig'fir li va li validayya va liman daxola baytiya mu'minav-va lil mu'minina "
     "val mu'minat.", "Nuh alayhissalom duosi."),
]
for ref, title, tr, note in Q:
    add(id="q_" + ref.replace(":", "_").replace("-", "_"), cat="quran", title=title, ayah=ref, tr=tr, note=note,
        src="Qur'on, " + ref)

# ================= TILOVAT VA HIFZ =================
add(id="h_istiaza", cat="hofiz", title="Tilovatdan oldin (isti'oza)", row=0, cut=("أَعُوذُ", "الرَّجِيمِ"), fix=[("مِنْ الشَّيْطَانِ", "مِنَ الشَّيْطَانِ")],
    src="Nahl surasi, 98-oyat", tr="A'uzu billahi minash-shaytonir rojim.", uz="Quvilgan shaytondan Allohning panohiga qochaman.")
add(id="h_zidni", cat="hofiz", title="Ilmimni ziyoda qil", ayah="20:114", tr="Robbi zidni 'ilma.", src="Qur'on, 20:114",
    note="Bu oyatda vahiy tugamasidan Qur'onni o'qishga shoshilmaslik ham buyurilgan.")
add(id="h_sharh", cat="hofiz", title="Ko'ksimni keng qil", ayah="20:25-28", src="Qur'on, 20:25-28",
    tr="Robbishroh li sadri. Va yassir li amri. Vahlul 'uqdatam-mil-lisani. Yafqohu qovli.")
add(id="h_rabi", cat="hofiz", title="Qur'onni qalbim bahori qil", row=156, src="Ahmad", tr=RABI_TR, uz=RABI_UZ,
    note="Kim g'am-tashvishda buni aytsa, Alloh g'amini ketkazib, o'rniga quvonch beradi.")
add(id="h_sajda", cat="hofiz", title="Tilovat sajdasida", row=110, src="Abu Dovud, Termiziy",
    tr="Sajada vajhiya lillazi xolaqohu va shaqqo sam'ahu va basorahu bi havlihi va quvvatih, fatabarokallohu ahsanul xoliqin.",
    uz="Yuzim uni yaratgan, o'z kuchi va quvvati bilan uning qulog'i va ko'zini ochgan Zotga sajda qildi. Yaratuvchilarning eng "
       "go'zali Alloh barakotlidir.")
add(id="h_sajda2", cat="hofiz", title="Tilovat sajdasida ajr so'rash", row=111, src="Termiziy",
    tr="Allohummaktub li biha 'indaka ajro, va zo' 'anni biha vizro, vaj'alha li 'indaka zuxro, va taqobbalha minni kama "
       "taqobbaltaha min 'abdika Dovud.",
    uz="Allohim, bu sajda sababli huzuringda menga ajr yoz, u sababli gunohimni ket, uni huzuringda men uchun zaxira qil va "
       "bandang Dovuddan qabul qilganingdek mendan ham qabul qil.")
add(id="h_majlis", cat="hofiz", title="Tilovat va majlis oxirida", row=232, src="Abu Dovud, Termiziy, Nasoiy",
    tr="Subhanakallohumma va bihamdika, ashhadu an la ilaha illa ant, astag'firuka va atubu ilayk.",
    uz="Allohim, Seni hamd bilan poklab yod etaman. Sendan o'zga iloh yo'q deb guvohlik beraman. Sendan mag'firat so'rayman va "
       "Senga tavba qilaman.",
    note="Majlisdagi behuda so'zlarga kafforat bo'ladi. Payg'ambarimiz tilovat va namozdan keyin ham shuni aytganlar (Nasoiy).")

# ================= UYQU =================
add(id="u_uygonish", cat="uyqu", title="Uyg'onganda", row=61, src="Buxoriy",
    tr="Alhamdu lillahillazi ahyana ba'da ma amatana va ilayhin-nushur.",
    uz="Bizni o'ldirganidan (uxlatganidan) keyin tiriltirgan Allohga hamd bo'lsin. Qayta tirilish Unga tomondir.")
add(id="u_uygonish2", cat="uyqu", title="Uyg'onganda shukr", row=63, src="Termiziy",
    tr="Alhamdu lillahillazi 'afani fi jasadi, va rodda 'alayya ruhi, va azina li bi zikrih.",
    uz="Jasadimga salomatlik bergan, ruhimni menga qaytargan va O'zini zikr qilishimga izn bergan Allohga hamd bo'lsin.")
add(id="u_bismika", cat="uyqu", title="Uxlashdan oldin", row=141, src="Buxoriy",
    tr="Bismika Allohumma amutu va ahya.", uz="Allohim, Sening isming bilan o'laman (uxlayman) va tirilaman (uyg'onaman).")
add(id="u_muavvizat", cat="uyqu", title="Ixlos, Falaq, Nos va puflash", ayah="112:1-114:6", tr=MUAVVIZAT_TR, count=3, src="Buxoriy",
    note="Kaftlarni jamlab ularga puflaydi, uch surani o'qiydi va qo'li yetgan joyiga, boshi va yuzidan boshlab surtadi. Buni "
         "uch marta qiladi.")
add(id="u_kursi", cat="uyqu", title="Uxlashdan oldin Oyatal kursi", ayah="2:255", tr=KURSI_TR, src="Buxoriy",
    note="Kim uxlashdan oldin o'qisa, tonggacha Alloh tomonidan qo'riqchi bo'ladi va shayton unga yaqinlashmaydi.")
add(id="u_baqara", cat="uyqu", title="Baqara surasining oxiri", ayah="2:285-286", tr=BAQARA_END_TR, src="Buxoriy, Muslim",
    note="Kim kechasi bu ikki oyatni o'qisa, unga kifoya qiladi.")
add(id="u_janbi", cat="uyqu", title="Yonboshlaganda", row=138, src="Buxoriy, Muslim",
    tr="Bismika robbi voza'tu janbi va bika arfa'uh, fa in amsakta nafsi farhamha, va in arsaltaha fahfazha bima tahfazu bihi "
       "'ibadakas-solihin.",
    uz="Robbim, Sening isming bilan yonboshimni qo'ydim va Sening izning bilan uni ko'taraman. Agar jonimni olib qolsang, unga rahm "
       "qil. Agar uni qo'yib yuborsang, solih bandalaringni qanday himoya qilsang, uni ham shunday himoya qil.")
add(id="u_qini", cat="uyqu", title="Azobingdan saqla", row=140, count=3, src="Abu Dovud, Termiziy",
    tr="Allohumma qini 'azabaka yavma tab'asu 'ibadak.", uz="Allohim, bandalaringni qayta tiriltiradigan kuningda meni azobingdan saqla.")
add(id="u_tasbih", cat="uyqu", title="Uxlashdan oldin tasbeh", row=142,
    fix=[("(ثلاثاً وثلاثين)", "،"), ("(أربعاً وثلاثينَ)", "")], src="Buxoriy, Muslim",
    tr="Subhanalloh (33 marta), Alhamdu lillah (33 marta), Allohu akbar (34 marta).",
    uz="Alloh pokdir (33 marta), hamd Allohgadir (33 marta), Alloh buyukdir (34 marta).",
    note="Payg'ambarimiz buni Fotima va Aliga xizmatkordan yaxshiroq deb o'rgatganlar.")
add(id="u_aslamtu", cat="uyqu", title="Uxlashdan oldin tavakkul", row=147, src="Buxoriy, Muslim",
    tr="Allohumma aslamtu nafsi ilayk, va favvaztu amri ilayk, va vajjahtu vajhi ilayk, va alja'tu zohri ilayk, rog'batan va "
       "rohbatan ilayk, la malja'a va la manja minka illa ilayk. Amantu bi kitabikallazi anzalt, va bi nabiyyikallazi arsalt.",
    uz="Allohim, o'zimni Senga topshirdim, ishimni Senga havola qildim, yuzimni Senga qaratdim, orqamni Senga suyadim: Senga rag'bat "
       "va Sendan qo'rquv bilan. Sendan qochib boradigan va qutuladigan joy yo'q, faqat Sening O'zingga. Sen nozil qilgan Kitobingga "
       "va Sen yuborgan Payg'ambaringga iymon keltirdim.",
    note="Kim shu kechasi vafot etsa, fitrat ustida vafot etadi.")
add(id="u_tunda", cat="uyqu", title="Tunda uyg'onib ketganda", row=148, src="Nasoiy, Hokim",
    tr="La ilaha illallohul vahidul qohhar, robbus-samavati val arzi va ma baynahumal 'azizul g'affar.",
    uz="Yagona, qahr qiluvchi Allohdan o'zga iloh yo'q. U osmonlar, yer va ularning orasidagi narsalarning Robbi, aziz va o'ta "
       "kechiruvchidir.")
add(id="u_qorqinch", cat="uyqu", title="Qo'rqib uyg'onganda", row=149, src="Abu Dovud, Termiziy",
    tr="A'uzu bi kalimatillahit-tammati min g'azobihi va 'iqobihi, va sharri 'ibadihi, va min hamazatish-shayatini va ay-yahzurun.",
    uz="Allohning mukammal kalimalari bilan Uning g'azabidan, iqobidan, bandalarining yomonligidan, shaytonlarning vasvasalaridan "
       "va ularning yonimga kelishidan panoh so'rayman.")

# ================= KUNDALIK =================
add(id="d_uydan", cat="kundalik", title="Uydan chiqayotganda", row=76, fix=[("وَلَاَ حَوْلَ", "وَلَا حَوْلَ")], src="Abu Dovud, Termiziy",
    tr="Bismillahi tavakkaltu 'alallohi, va la havla va la quvvata illa billah.",
    uz="Allohning nomi bilan. Allohga tavakkal qildim. Kuch ham, quvvat ham faqat Alloh bilandir.",
    note="Bu aytilganda \"Hidoyat topding, kifoya qilinding va saqlanding\" deyiladi va shayton undan uzoqlashadi.")
add(id="d_uyga", cat="kundalik", title="Uyga kirganda", row=78, cut=("بِسْمِ اللَّهِ", "تَوَكَّلْنَا"), src="Abu Dovud",
    tr="Bismillahi valajna, va bismillahi xorojna, va 'alallohi robbina tavakkalna.",
    uz="Allohning nomi bilan kirdik, Allohning nomi bilan chiqdik va Robbimiz Allohga tavakkal qildik.",
    note="So'ng oila a'zolariga salom beradi.")
add(id="d_masjidga", cat="kundalik", title="Masjidga kirganda", row=80, cut=("بِسْمِ اللَّهِ، وَالصَّلَاةُ", "رَحْمَتِكَ"),
    fix=[("رَسُولِ اللَّهِ اللَّهُمَّ", "رَسُولِ اللَّهِ، اللَّهُمَّ")], src="Muslim, Abu Dovud",
    tr="Bismillahi vas-solatu vas-salamu 'ala rosulillah. Allohummaftah li abvaba rohmatik.",
    uz="Allohning nomi bilan. Allohning Rasuliga salovat va salom bo'lsin. Allohim, menga rahmating eshiklarini och.",
    note="Masjidga o'ng oyoq bilan kiriladi.")
add(id="d_masjiddan", cat="kundalik", title="Masjiddan chiqqanda", row=81, cut=("بِسْمِ اللَّهِ", "الرَّجِيمِ"), src="Muslim, Ibn Moja",
    tr="Bismillahi vas-solatu vas-salamu 'ala rosulillah. Allohumma inni as'aluka min fazlik. Allohumma'simni minash-shaytonir rojim.",
    uz="Allohning nomi bilan. Allohning Rasuliga salovat va salom bo'lsin. Allohim, Sendan fazlingni so'rayman. Allohim, meni "
       "quvilgan shaytondan saqla.",
    note="Masjiddan chap oyoq bilan chiqiladi.")
add(id="d_hojat_kir", cat="kundalik", title="Hojatxonaga kirishda", row=70, fix=[("بِسْمِ اللَّهِ اللَّهُمَّ", "بِسْمِ اللَّهِ، اللَّهُمَّ")], src="Buxoriy, Muslim",
    tr="Bismillah. Allohumma inni a'uzu bika minal xubusi val xoba'is.",
    uz="Allohning nomi bilan. Allohim, erkak va ayol shaytonlardan (barcha nopoklikdan) Sening panohingga qochaman.")
add(id="d_hojat_chiq", cat="kundalik", title="Hojatxonadan chiqqanda", row=71, src="Abu Dovud, Termiziy",
    tr="G'ufronak.", uz="(Allohim,) Sendan mag'firat so'rayman.")
add(id="d_tahorat", cat="kundalik", title="Tahoratdan keyin", rows=[73, 74], src="Muslim, Termiziy",
    tr="Ashhadu an la ilaha illallohu vahdahu la sharika lah, va ashhadu anna Muhammadan 'abduhu va rosuluh. Allohummaj'alni "
       "minat-tavvabina vaj'alni minal mutatohhirin.",
    uz="Yolg'iz Allohdan o'zga iloh yo'q, Uning sherigi yo'q deb guvohlik beraman va Muhammad Uning bandasi va Rasuli deb "
       "guvohlik beraman. Allohim, meni tavba qiluvchilardan va poklanuvchilardan qil.",
    note="Kim buni aytsa, jannatning sakkiz eshigi ochiladi, xohlaganidan kiradi.")
add(id="d_kiyim", cat="kundalik", title="Kiyim kiyganda", row=65, fix=[("(الثَّوْبَ) ", ""), ("وَلاَ قُوَّة...", "وَلاَ قُوَّةٍ")], src="Abu Dovud, Termiziy",
    tr="Alhamdu lillahillazi kasani haza va rozaqonihi min g'oyri havlin minni va la quvvah.",
    uz="Menga buni kiydirgan va mening kuch-quvvatimsiz uni rizq qilib bergan Allohga hamd bo'lsin.",
    note="Kim buni aytsa, oldingi gunohlari kechiriladi.")
add(id="d_yangi_kiyim", cat="kundalik", title="Yangi kiyim kiyganda", row=66, src="Abu Dovud, Termiziy",
    tr="Allohumma lakal hamdu anta kasavtanihi, as'aluka min xoyrihi va xoyri ma suni'a lah, va a'uzu bika min sharrihi va sharri ma suni'a lah.",
    uz="Allohim, Senga hamd bo'lsin, uni menga Sen kiydirding. Sendan uning yaxshiligini va u nima uchun yaratilgan bo'lsa, "
       "o'shaning yaxshiligini so'rayman. Uning yomonligidan va u nima uchun yaratilgan bo'lsa, o'shaning yomonligidan panoh so'rayman.")
add(id="d_ovqat", cat="kundalik", title="Ovqatdan oldin", row=214,
    parts=[("بِسْمِ اللَّهِ", "بِسْمِ اللَّهِ"), ("بسمِ اللَّهِ فِي", "وَآخِرِهِ")], fix=[("بسمِ اللَّهِ فِي", "بِسْمِ اللَّهِ فِي")],
    src="Abu Dovud, Termiziy",
    tr="Bismillah.\n(Esdan chiqsa:) Bismillahi fi avvalihi va axirih.",
    uz="Allohning nomi bilan.\n(Boshida aytish esdan chiqsa:) Boshida ham, oxirida ham Allohning nomi bilan.")
add(id="d_ovqat_keyin", cat="kundalik", title="Ovqatdan keyin", row=216, src="Abu Dovud, Termiziy, Ibn Moja",
    tr="Alhamdu lillahillazi at'amani haza va rozaqonihi min g'oyri havlin minni va la quvvah.",
    uz="Menga buni yedirgan va mening kuch-quvvatimsiz rizq qilib bergan Allohga hamd bo'lsin.",
    note="Kim buni aytsa, oldingi gunohlari kechiriladi.")
add(id="d_mezbon", cat="kundalik", title="Mezbon haqqiga duo", row=218, src="Muslim",
    tr="Allohumma barik lahum fima rozaqtahum, vag'fir lahum varhamhum.",
    uz="Allohim, ularga bergan rizqingda baraka ber, ularni kechir va ularga rahm qil.")
add(id="d_aksirish", cat="kundalik", title="Aksirganda", row=224,
    parts=[("الْحَمْدُ لِلَّهِ", "الْحَمْدُ لِلَّهِ"), ("يَرْحَمُكَ اللَّهُ", "يَرْحَمُكَ اللَّهُ"), ("يَهْدِيكُمُ اللَّهُ", "بَالَكُمْ")],
    src="Buxoriy",
    tr="Alhamdu lillah.\nYarhamukalloh.\nYahdikumullohu va yuslihu balakum.",
    uz="Aksirgan kishi: \"Hamd Allohga.\"\nEshitgan kishi: \"Alloh senga rahm qilsin.\"\nAksirgan javobi: \"Alloh sizlarni hidoyat "
       "qilsin va holingizni isloh qilsin.\"")
add(id="d_nikoh", cat="kundalik", title="Yangi turmush qurganlarga", row=226, src="Abu Dovud, Termiziy",
    tr="Barokallohu laka va baroka 'alayka va jama'a baynakuma fi xoyr.",
    uz="Alloh senga baraka bersin, senga barakasini yog'dirsin va ikkingizni yaxshilikda jamlasin.")
add(id="d_jazak", cat="kundalik", title="Yaxshilik qilganga", row=234, src="Termiziy",
    tr="Jazakallohu xoyro.", uz="Alloh senga yaxshilik bilan mukofot bersin.")
add(id="d_bozor", cat="kundalik", title="Bozorga kirganda", row=245, src="Termiziy, Ibn Moja",
    tr="La ilaha illallohu vahdahu la sharika lah, lahul mulku va lahul hamd, yuhyi va yumitu va huva hayyun la yamut, biyadihil "
       "xoyr, va huva 'ala kulli shay'in qodir.",
    uz="Yolg'iz Allohdan o'zga iloh yo'q, Uning sherigi yo'q. Mulk ham, hamd ham Unikidir. U tiriltiradi va o'ldiradi. U o'lmaydigan "
       "Tirikdir. Yaxshilik Uning qo'lida. U har narsaga qodirdir.")
add(id="d_xursand", cat="kundalik", title="Xursand yoki xafa bo'lganda", row=254,
    parts=[("الْحَمْدُ لِلَّهِ الَّذِي", "الصَّالِحَاتُ"), ("الْحَمْدُ لِلَّهِ عَلَى", "حَالٍ")], src="Ibn Moja, Hokim",
    tr="Alhamdu lillahillazi bi ni'matihi tatimmus-solihat.\nAlhamdu lillahi 'ala kulli hal.",
    uz="(Xursand bo'lganda:) Ne'mati bilan yaxshi ishlar to'liq bo'ladigan Allohga hamd bo'lsin.\n(Yoqmagan ish bo'lganda:) "
       "Har qanday holda ham Allohga hamd bo'lsin.")

# ================= RAMAZON =================
add(id="r_saharlik", cat="ramazon", title="Saharlik duosi (niyat)",
    ar="نَوَيْتُ أَنْ أَصُومَ صَوْمَ شَهْرِ رَمَضَانَ مِنَ الْفَجْرِ إِلَى الْمَغْرِبِ خَالِصًا لِلَّهِ تَعَالَى، اللَّهُ أَكْبَرُ",
    src="O'zbekiston musulmonlari idorasi taqvimidagi niyat",
    tr="Navaytu an asuma sovma shahri Ramazona minal fajri ilal mag'ribi, xolisan lillahi ta'ala. Allohu akbar.",
    uz="Ramazon oyining ro'zasini subhdan to kun botguncha xolis Alloh taolo uchun tutishni niyat qildim. Alloh buyukdir.",
    note="Niyat qalb bilan qilinadi, til bilan aytish yaxshi.")
add(id="r_iftorlik", cat="ramazon", title="Iftorlik duosi",
    ar="اللَّهُمَّ لَكَ صُمْتُ وَبِكَ آمَنْتُ وَعَلَيْكَ تَوَكَّلْتُ وَعَلَى رِزْقِكَ أَفْطَرْتُ، فَاغْفِرْ لِي يَا غَفَّارُ مَا قَدَّمْتُ وَمَا أَخَّرْتُ",
    src="Hanafiy faqihlar kitoblarida; qisqa shakli — Abu Dovud",
    tr="Allohumma laka sumtu va bika amantu va 'alayka tavakkaltu va 'ala rizqika aftartu, fag'firli ya G'offaru ma qoddamtu va ma axxortu.",
    uz="Allohim, Sen uchun ro'za tutdim, Senga iymon keltirdim, Senga tavakkal qildim va bergan rizqing bilan og'iz ochdim. "
       "Ey gunohlarni kechiruvchi Zot, mening oldingi va keyingi gunohlarimni kechir.")
add(id="r_zahaba", cat="ramazon", title="Og'iz ochgandan keyin", row=212, src="Abu Dovud",
    tr="Zahabaz-zoma'u vabtallatil 'uruqu va sabatal ajru in sha Alloh.",
    uz="Chanqoq ketdi, tomirlar namlandi va, Alloh xohlasa, ajr sobit bo'ldi.")
add(id="r_rahmat", cat="ramazon", title="Iftorda mag'firat so'rash", row=213, src="Ibn Moja",
    tr="Allohumma inni as'aluka bi rohmatikallati vasi'at kulla shay'in an tag'fira li.",
    uz="Allohim, hamma narsani qamrab olgan rahmating bilan so'raymanki, meni kechirgin.")
add(id="r_qadr", cat="ramazon", title="Qadr kechasi duosi", ar="اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
    src="Termiziy, Ibn Moja",
    tr="Allohumma innaka 'afuvvun tuhibbul 'afva fa'fu 'anni.",
    uz="Allohim, albatta Sen afv qiluvchisan, afvni yaxshi ko'rasan, meni afv qil.",
    note="Oisha onamiz Qadr kechasida nima deyishni so'raganlarida Payg'ambarimiz shuni o'rgatganlar.")

# ================= SAFAR =================
add(id="s_minish", cat="safar", title="Ulovga minganda", row=242, fix=[("لِلَّهِ سُبْحَانَ", "لِلَّهِ، سُبْحَانَ")], src="Abu Dovud, Termiziy",
    tr="Bismillah, valhamdu lillah. Subhanallazi saxxoro lana haza va ma kunna lahu muqrinin. Va inna ila robbina lamunqolibun. "
       "Alhamdu lillah, alhamdu lillah, alhamdu lillah. Allohu akbar, Allohu akbar, Allohu akbar. Subhanakallohumma inni zolamtu "
       "nafsi fag'firli, fa innahu la yag'firuz-zunuba illa ant.",
    uz="Allohning nomi bilan. Hamd Allohga. Bizga buni bo'ysundirgan Zot pokdir, biz bunga qodir emas edik. Albatta, biz Robbimizga "
       "qaytuvchimiz. Hamd Allohga (3 marta). Alloh buyukdir (3 marta). Allohim, Sen poksan, men o'zimga zulm qildim, meni kechir, "
       "chunki gunohlarni faqat Sen kechirasan.")
add(id="s_safar", cat="safar", title="Safar duosi", row=243, fix=[("مُقْرِنِينَ وَإِنَّا", "مُقْرِنِينَ، وَإِنَّا"), ("لَمُنقَلِبُونَ اللَّهُمَّ", "لَمُنقَلِبُونَ، اللَّهُمَّ")], cut=("اللَّهُ أَكْبَرُ، اللَّهُ أَكْبَرُ", "فِي الْمَالِ وَالْأَهْلِ"), src="Muslim",
    tr="Allohu akbar, Allohu akbar, Allohu akbar. Subhanallazi saxxoro lana haza va ma kunna lahu muqrinin. Va inna ila robbina "
       "lamunqolibun. Allohumma inna nas'aluka fi safarina hazal birro vat-taqva, va minal 'amali ma tarzo. Allohumma havvin 'alayna "
       "safarana haza vatvi 'anna bu'dah. Allohumma antas-sohibu fis-safar, val xolifatu fil ahl. Allohumma inni a'uzu bika min "
       "va'sa'is-safar, va ka'abatil manzar, va su'il munqolabi fil mali val ahl.",
    uz="Alloh buyukdir (3 marta). Bizga buni bo'ysundirgan Zot pokdir, biz bunga qodir emas edik. Albatta, biz Robbimizga qaytuvchimiz. "
       "Allohim, biz Sendan ushbu safarimizda yaxshilik va taqvo hamda Sen rozi bo'ladigan amalni so'raymiz. Allohim, bu safarimizni "
       "bizga oson qil va uzoqligini qisqart. Allohim, Sen safarda hamroh va ortimizdagi ahlimizga qaraguvchisan. Allohim, safar "
       "mashaqqatidan, ko'ngilsiz manzaradan va molu ahlimizga yomon holda qaytishdan Sening panohingga qochaman.",
    note="Qaytishda ham shularni aytib, \"Oyibuna, toibuna, 'obiduna, li robbina hamidun\" deb qo'shadi.")
add(id="s_qaytish", cat="safar", title="Safardan qaytganda", row=253, cut=("آيِبُونَ", "حَامِدُونَ"), src="Buxoriy, Muslim",
    tr="Oyibuna, toibuna, 'obiduna, li robbina hamidun.",
    uz="Qaytuvchimiz, tavba qiluvchimiz, ibodat qiluvchimiz, Robbimizga hamd aytuvchimiz.")
add(id="s_vido", cat="safar", title="Safarga ketayotganni kuzatganda", row=248, src="Abu Dovud, Termiziy",
    tr="Astavdi'ullaha dinaka va amanataka va xovatima 'amalik.",
    uz="Diningni, omonatingni va amallaringning oxirini Allohga omonat topshiraman.")
add(id="s_vido2", cat="safar", title="Musofir qoluvchilarga", row=247, src="Ibn Moja, Ahmad",
    tr="Astavdi'ukumullohallazi la tazi'u vado'i'uh.", uz="Sizlarni omonatlari zoye bo'lmaydigan Allohga omonat topshiraman.")
add(id="s_zuvvad", cat="safar", title="Musofirga duo", row=249, src="Termiziy",
    tr="Zavvadakallohut-taqva, va g'afaro zanbaka, va yassaro lakal xoyro haysu ma kunt.",
    uz="Alloh senga taqvoni yo'l ozig'i qilsin, gunohingni kechirsin va qayerda bo'lsang ham yaxshilikni oson qilsin.")

# ================= QIYINCHILIKDA =================
add(id="q_hamm", cat="qiyin", title="G'am va tashvishda", row=157, src="Buxoriy",
    tr="Allohumma inni a'uzu bika minal hammi val hazan, val 'ajzi val kasal, val buxli val jubn, va zola'id-dayni va g'olabatir-rijal.",
    uz="Allohim, g'am va qayg'udan, ojizlik va dangasalikdan, baxillik va qo'rqoqlikdan, qarz og'irligidan va odamlarning "
       "zo'ravonligidan Sening panohingga qochaman.")
add(id="q_rabi", cat="qiyin", title="Qattiq g'amda", row=156, src="Ahmad", tr=RABI_TR, uz=RABI_UZ,
    note="Kim g'am-tashvishda buni aytsa, Alloh g'amini ketkazib, o'rniga quvonch beradi.")
add(id="q_karb", cat="qiyin", title="Og'ir kunda", row=158, src="Buxoriy, Muslim",
    tr="La ilaha illallohul 'aziymul halim. La ilaha illallohu robbul 'arshil 'aziym. La ilaha illallohu robbus-samavati va "
       "robbul arzi va robbul 'arshil karim.",
    uz="Ulug' va halim Allohdan o'zga iloh yo'q. Ulug' Arshning Robbi Allohdan o'zga iloh yo'q. Osmonlarning Robbi, yerning Robbi "
       "va karamli Arshning Robbi Allohdan o'zga iloh yo'q.")
add(id="q_karb2", cat="qiyin", title="Rahmatingdan umidvorman", row=159, src="Abu Dovud",
    tr="Allohumma rohmataka arju, fala takilni ila nafsi torfata 'ayn, va aslih li sha'ni kullah, la ilaha illa ant.",
    uz="Allohim, rahmatingdan umid qilaman. Meni ko'z ochib-yumguncha ham o'z nafsimga topshirib qo'yma. Barcha ishlarimni isloh qil. "
       "Sendan o'zga iloh yo'q.")
add(id="q_yunus", cat="qiyin", title="Yunus alayhissalom duosi", row=160, src="Termiziy",
    tr="La ilaha illa anta subhanaka inni kuntu minaz-zolimin.", uz="Sendan o'zga iloh yo'q. Sen poksan. Albatta, men zolimlardan bo'ldim.")
add(id="q_karb3", cat="qiyin", title="Alloh mening Robbim", row=161, src="Abu Dovud",
    tr="Allohu Allohu robbi la ushriku bihi shay'a.", uz="Alloh, Alloh mening Robbim. Unga hech narsani sherik qilmayman.")
add(id="q_qarz", cat="qiyin", title="Qarzdan qutulish uchun", row=172, src="Termiziy",
    tr="Allohummakfini bi halalika 'an haromik, va ag'nini bi fazlika 'amman sivak.",
    uz="Allohim, haloling bilan meni haromingdan behojat qil va fazling bilan meni Sendan boshqalardan behojat qil.",
    note="Tog'dek qarzi bo'lsa ham, Alloh uni ado qilib beradi.")
add(id="q_oson", cat="qiyin", title="Ish qiyin bo'lganda", row=175, src="Ibn Hibbon",
    tr="Allohumma la sahla illa ma ja'altahu sahla, va anta taj'alul hazna iza shi'ta sahla.",
    uz="Allohim, Sen oson qilgan narsadan boshqa oson narsa yo'q. Sen xohlasang, qiyinni ham oson qilasan.")
add(id="q_musibat", cat="qiyin", title="Musibat yetganda", row=190, src="Muslim",
    tr="Inna lillahi va inna ilayhi roji'un. Allohumma'jurni fi musibati va axlif li xoyron minha.",
    uz="Albatta, biz Allohnikimiz va albatta Unga qaytuvchimiz. Allohim, musibatim uchun menga ajr ber va o'rniga undan yaxshirog'ini ber.")
add(id="q_qadar", cat="qiyin", title="Yoqmagan ish bo'lganda", row=180, src="Muslim",
    tr="Qoddarollohu va ma sha'a fa'al.", uz="Alloh taqdir qildi, xohlaganini qildi.")
add(id="q_gazab", cat="qiyin", title="G'azablanganda", row=229, src="Buxoriy, Muslim",
    tr="A'uzu billahi minash-shaytonir rojim.", uz="Quvilgan shaytondan Allohning panohiga qochaman.")
add(id="q_vasvasa", cat="qiyin", title="Iymonga vasvasa kelganda", row=170, cut=("آمَنْتُ", "وَرُسُلِهِ"), src="Muslim",
    tr="Amantu billahi va rusulih.", uz="Allohga va Uning payg'ambarlariga iymon keltirdim.")

# ================= ISTIG'FOR VA TASBEH =================
add(id="i_sayyid", cat="istigfor", title="Sayyidul istig'for", row=5, src="Buxoriy", tr=SAYYID_TR, uz=SAYYID_UZ,
    note="Istig'forning eng afzali.")
add(id="i_azim", cat="istigfor", title="Astag'firullohal 'aziym", row=24, count=3, src="Abu Dovud, Termiziy",
    tr="Astag'firullohal 'aziymallazi la ilaha illa huval hayyul qoyyumu va atubu ilayh.",
    uz="O'zidan o'zga iloh yo'q, Tirik va Qoyyum bo'lgan ulug' Allohdan mag'firat so'rayman va Unga tavba qilaman.",
    note="Kim buni aytsa, jangdan qochgan bo'lsa ham kechiriladi.")
add(id="i_100", cat="istigfor", title="Kuniga yuz marta istig'for", row=30, count=100, src="Buxoriy, Muslim",
    tr="Astag'firulloha va atubu ilayh.", uz="Allohdan mag'firat so'rayman va Unga tavba qilaman.")
add(id="i_kalimatan", cat="istigfor", title="Tilga yengil, tarozida og'ir", row=292,
    cut=("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", "سُبْحانَ اللَّهِ الْعَظِيمِ"), src="Buxoriy, Muslim",
    tr="Subhanallohi va bihamdihi, subhanallohil 'aziym.", uz="Allohni hamd bilan poklab yod etaman. Ulug' Allohni poklab yod etaman.",
    note="Bu ikki kalima tilga yengil, tarozida og'ir va Rahmonga mahbubdir.")
add(id="i_baqiyat", cat="istigfor", title="Eng suyukli to'rt kalima", row=293,
    cut=("سُبْحَانَ اللَّهِ، وَالْحَمْدُ", "وَاللَّهُ أَكْبَرُ"), src="Muslim",
    tr="Subhanalloh, valhamdu lillah, va la ilaha illalloh, vallohu akbar.",
    uz="Alloh pokdir, hamd Allohgadir, Allohdan o'zga iloh yo'q, Alloh buyukdir.",
    note="Bu so'zlarni aytish quyosh chiqqan barcha narsadan suyukliroqdir.")
add(id="i_havqala", cat="istigfor", title="Jannat xazinasi", row=296, cut=("لاَ حَوْلَ", "بِاللَّهِ"), src="Buxoriy, Muslim",
    tr="La havla va la quvvata illa billah.", uz="Kuch ham, quvvat ham faqat Alloh bilandir.",
    note="Bu jannat xazinalaridan bir xazinadir.")
add(id="i_subhan", cat="istigfor", title="Subhanallohi va bihamdih", row=29, count=100, src="Muslim",
    tr="Subhanallohi va bihamdih.", uz="Allohni hamd bilan poklab yod etaman.",
    note="Kim kuniga yuz marta aytsa, dengiz ko'pigicha bo'lsa ham xatolari kechiriladi (Buxoriy).")
add(id="i_tahlil", cat="istigfor", title="La ilaha illallohu vahdahu", row=28, count=100, fix=TAHLIL_FIX, src="Buxoriy, Muslim",
    tr=TAHLIL_TR, uz=TAHLIL_UZ)
add(id="i_salovat", cat="istigfor", title="Salovat", row=21, count=10, src="Tabaroniy", tr=SALOVAT_TR, uz=SALOVAT_UZ)
add(id="i_besh", cat="istigfor", title="Besh narsa so'rash", row=299, cut=("اللَّهُمَّ اغْفِرْ", "وَارْزُقْنِي"), fix=[("اغْفِرِ لِي", "اغْفِرْ لِي")], src="Muslim",
    tr="Allohummag'firli, varhamni, vahdini, va 'afini, varzuqni.",
    uz="Allohim, meni kechir, menga rahm qil, meni hidoyat qil, menga ofiyat ber va menga rizq ber.")

# ================= BEMOR VA MARHUMLAR =================
add(id="b_labas", cat="bemor", title="Bemorni ko'rganda", row=183, src="Buxoriy",
    tr="La ba'sa tohurun in sha Alloh.", uz="Zarari yo'q, Alloh xohlasa, (bu kasallik gunohlardan) poklovchidir.")
add(id="b_shifo", cat="bemor", title="Bemorga shifo so'rash", row=184, count=7, src="Abu Dovud, Termiziy",
    tr="As'alullohal 'aziyma robbal 'arshil 'aziymi ay-yashfiyak.",
    uz="Ulug' Arshning Robbi, ulug' Allohdan senga shifo berishini so'rayman.",
    note="Ajali yetmagan bemor uchun yetti marta aytilsa, Alloh unga shifo beradi.")
add(id="b_ogriq", cat="bemor", title="Badanda og'riq bo'lganda", row=279,
    parts=[("بِسْمِ اللَّهِ", "بِسْمِ اللَّهِ"), ("أَعُوذُ بِاللَّهِ", "وَأُحَاذِرُ")], src="Muslim",
    tr="Bismillah (3 marta).\nA'uzu billahi va qudratihi min sharri ma ajidu va uhaziru (7 marta).",
    uz="Allohning nomi bilan (3 marta).\nSezayotgan va qo'rqayotgan narsamning yomonligidan Alloh va Uning qudrati bilan panoh "
       "so'rayman (7 marta).",
    note="Qo'lni og'riyotgan joyga qo'yib aytiladi.")
add(id="b_janoza", cat="bemor", title="Janoza duosi", row=193, src="Termiziy, Abu Dovud, Ibn Moja",
    tr="Allohummag'fir li hayyina va mayyitina, va shahidina va g'o'ibina, va sog'irina va kabirina, va zakarina va unsana. "
       "Allohumma man ahyaytahu minna fa ahyihi 'alal islam, va man tavaffaytahu minna fatavaffahu 'alal iyman. Allohumma la "
       "tahrimna ajrahu va la tuzillana ba'dah.",
    uz="Allohim, tirigimizni va o'ligimizni, hozirimizni va g'oyibimizni, kichigimizni va kattamizni, erkagimizni va ayolimizni "
       "kechir. Allohim, bizdan kimni tirik qoldirsang, Islomda yashat, kimni vafot ettirsang, iymon bilan vafot ettir. Allohim, "
       "bizni uning ajridan mahrum qilma va undan keyin bizni yo'ldan ozdirma.",
    note="Hanafiy mazhabida janoza namozining uchinchi takbiridan keyin o'qiladi.")
add(id="b_mayyit", cat="bemor", title="Marhum uchun duo", row=192, src="Muslim",
    tr="Allohummag'fir lahu varhamhu, va 'afihi va'fu 'anhu, va akrim nuzulahu, va vassi' mudxolahu, vag'silhu bil ma'i vas-salji "
       "val barod, va naqqihi minal xoto'ya kama naqqaytas-savbal abyaza minad-danas, va abdilhu doron xoyron min dorihi, va ahlan "
       "xoyron min ahlihi, va zavjan xoyron min zavjihi, va adxilhul jannata, va a'izhu min 'azabil qobri va 'azabin-nar.",
    uz="Allohim, uni kechir, unga rahm qil, unga ofiyat ber va uni afv et. Uning manzilini hurmatli qil, kirish joyini keng qil. "
       "Uni suv, qor va do'l bilan yuv. Oq kiyimni kirdan tozalaganingdek, uni xatolardan tozala. Unga hovlisidan yaxshiroq hovli, "
       "ahlidan yaxshiroq ahl va juftidan yaxshiroq juft ber. Uni jannatga kirit va qabr azobidan hamda do'zax azobidan saqla.")
add(id="b_taziya", cat="bemor", title="Ta'ziya bildirganda", row=198, cut=("إِنَّ لِلَّهِ", "مُسَمَّى"),
    fix=[("إِنَّ للَّهِ", "إِنَّ لِلَّهِ")], src="Buxoriy, Muslim",
    tr="Inna lillahi ma axoza va lahu ma a'to, va kullu shay'in 'indahu bi ajalim-musamma.",
    uz="Albatta, olgan narsasi ham Allohniki, bergan narsasi ham Uniki. Uning huzurida har bir narsaning belgilangan muddati bor.",
    note="So'ng \"Sabr qiling va savobini Allohdan umid qiling\" deyiladi.")
add(id="b_dafn", cat="bemor", title="Dafndan keyin", row=200, src="Abu Dovud",
    tr="Allohummag'fir lahu, Allohumma sabbithu.", uz="Allohim, uni kechir. Allohim, uni (savolda) sobit qil.")
add(id="b_qabr", cat="bemor", title="Qabristonni ziyorat qilganda", row=201, fix=[("أَسْاَلُ", "أَسْأَلُ"), ("وَالْمُسْتأْخِرِينَ أَسْأَلُ", "وَالْمُسْتأْخِرِينَ، أَسْأَلُ")], src="Muslim",
    tr="As-salamu 'alaykum ahlad-diyari minal mu'minina val muslimin, va inna in sha Allohu bikum lahiqun, va yarhamullohul "
       "mustaqdimina minna val musta'xirin. As'alulloha lana va lakumul 'afiyah.",
    uz="Ey bu diyorning mo'min va musulmon ahli, sizlarga salom bo'lsin. Alloh xohlasa, biz ham sizlarga qo'shilguvchimiz. Alloh "
       "bizdan oldin ketganlarga ham, keyin qolganlarga ham rahm qilsin. Allohdan biz uchun ham, sizlar uchun ham ofiyat so'rayman.")

# ================= TABIAT =================
add(id="tb_yomgir", cat="tabiat", title="Yomg'ir yog'ganda", row=208, src="Buxoriy",
    tr="Allohumma soyyiban nafi'a.", uz="Allohim, foydali yomg'ir qil.")
add(id="tb_yomgirdan", cat="tabiat", title="Yomg'irdan keyin", row=209, src="Buxoriy, Muslim",
    tr="Mutirna bi fazlillahi va rohmatih.", uz="Allohning fazli va rahmati bilan bizga yomg'ir yog'dirildi.")
add(id="tb_sorash", cat="tabiat", title="Yomg'ir so'rash", row=205, src="Abu Dovud",
    tr="Allohummasqina g'oysan mug'isan mari'an mari'a, nafi'an g'oyra zorr, 'ajilan g'oyra ajil.",
    uz="Allohim, bizni yordam beruvchi, yoqimli, hosil beruvchi, zararsiz foydali, kechiktirmasdan tez yog'adigan yomg'ir bilan sug'or.")
add(id="tb_shamol", cat="tabiat", title="Shamol esganda", row=203, src="Muslim",
    tr="Allohumma inni as'aluka xoyroha va xoyro ma fiha va xoyro ma ursilat bih, va a'uzu bika min sharriha va sharri ma fiha va "
       "sharri ma ursilat bih.",
    uz="Allohim, Sendan uning yaxshiligini, undagi narsaning yaxshiligini va u nima bilan yuborilgan bo'lsa, o'shaning yaxshiligini "
       "so'rayman. Uning yomonligidan, undagi narsaning yomonligidan va u nima bilan yuborilgan bo'lsa, o'shaning yomonligidan "
       "Sening panohingga qochaman.")
add(id="tb_momaqaldiroq", cat="tabiat", title="Momaqaldiroq eshitilganda", row=204, src="Imom Molik, \"Muvatto\"",
    tr="Subhanallazi yusabbihur-ro'du bi hamdihi val mala'ikatu min xifatih.",
    uz="Momaqaldiroq Uni hamd bilan poklab yod etadigan, farishtalar esa Uning qo'rquvidan tasbeh aytadigan Zot pokdir.")
add(id="tb_hilol", cat="tabiat", title="Yangi oyni ko'rganda", row=211, src="Termiziy, Dorimiy",
    tr="Allohu akbar. Allohumma ahillahu 'alayna bil amni val iymani vas-salamati val islami vat-tavfiqi lima tuhibbu robbana va "
       "tarzo. Robbuna va robbukalloh.",
    uz="Alloh buyukdir. Allohim, bu oyni bizga omonlik, iymon, salomatlik va Islom bilan hamda Robbimiz, Sen yaxshi ko'rgan va rozi "
       "bo'lgan ishlarga muvaffaqiyat bilan chiqar. (Ey oy,) bizning Robbimiz ham, sening Robbing ham Allohdir.")


# ---------------------------------------------------------------- yasash
def nfc(t):
    """Harakatlar tartibi manbada har xil (shadda+fatha / fatha+shadda) — hammasi NFC ga keltiriladi."""
    return unicodedata.normalize("NFC", t)


def clean(t):
    t = nfc(t).replace("\u0640", "")
    t = t.replace("\r", "")
    for a, b in (("أَعوذُبِكَ", "أَعوذُ بِكَ"), ("أَنَّ ُ", "أَنَّ")):
        t = t.replace(a, b)
    for ch in ("((", "))", "(", ")", "[", "]", "﴿", "﴾", "*"):
        t = t.replace(ch, " ")
    t = t.replace(",", "،")
    t = re.sub(r"([\u064B-\u0652])\1+", r"\1", t)
    t = re.sub(r"(?<=\s)" + nfc("للَّهِ"), nfc("لِلَّهِ"), t)
    t = re.sub(r"[ \t\u00a0]+", " ", t)
    t = re.sub(r" +([،.:؛])", r"\1", t)
    t = re.sub(r"،(?=\S)", "، ", t)
    t = re.sub(r"(،\s*)+", "، ", t)
    t = "\n".join(line.strip() for line in t.split("\n"))
    t = t.strip()
    t = re.sub(r"[\s،.:؛]+$", "", t)
    return t


def cut(text, start, end, eid):
    start, end = nfc(start), nfc(end)
    i = text.find(start)
    if i < 0:
        raise SystemExit(f"{eid}: boshi topilmadi: {start}")
    j = text.find(end, i + len(start) if start != end else i)
    if j < 0:
        raise SystemExit(f"{eid}: oxiri topilmadi: {end}")
    return text[i:j + len(end)]


def apply_fix(t, fixes):
    t = nfc(t)
    for a, b in fixes:
        t = t.replace(nfc(a), nfc(b))
    return t


def build(rows):
    out = []
    ids = set()
    for e in E:
        if e["id"] in ids:
            raise SystemExit("takroriy id: " + e["id"])
        ids.add(e["id"])
        d = {"id": e["id"], "cat": e["cat"], "title": e["title"]}
        fixes = e.get("fix", [])
        if "ayah" in e:
            d["ayah"] = e["ayah"]
        elif "ar" in e:
            d["ar"] = nfc(e["ar"])
        else:
            srcs = e.get("rows") or [e["row"]]
            texts = []
            for r in srcs:
                txt = apply_fix(clean(apply_fix(rows[r][1], fixes)), fixes)
                if "parts" in e:
                    texts.extend(clean(cut(txt, apply_fix(a, fixes), apply_fix(b, fixes), e["id"])) for a, b in e["parts"])
                    continue
                if "cut" in e:
                    txt = clean(cut(txt, e["cut"][0], e["cut"][1], e["id"]))
                texts.append(txt)
            d["ar"] = "\n".join(texts)
        for k in ("tr", "uz", "src", "note"):
            if e.get(k):
                d[k] = e[k]
        if e.get("count", 1) > 1:
            d["count"] = e["count"]
        if "ayah" not in d and not d.get("uz"):
            raise SystemExit("ma'nosi yo'q: " + e["id"])
        if "ar" in d and re.search(r"[A-Za-z]", d["ar"]):
            raise SystemExit("arabcha matnda lotin harfi: " + e["id"])
        if "'" in d.get("title", "") and "ʻ" in d.get("title", ""):
            raise SystemExit("apostrof aralash: " + e["id"])
        out.append(d)
    used = {d["cat"] for d in out}
    cats = [{"id": c, "title": t, "icon": i} for c, t, i in CATS if c in used]
    return {"version": 1, "source": "Hisnul Muslim (Said al-Qahtoniy); Qur'on oyatlari mushaf bazasidan", "categories": cats, "duas": out}


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "build", "duas-cache", "azkar.json")
    if not os.path.exists(path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with urllib.request.urlopen(SRC_URL, timeout=60) as r:
            data = r.read()
        with open(path, "wb") as f:
            f.write(data)
    with open(path, encoding="utf-8") as f:
        rows = json.load(f)["rows"]
    book = build(rows)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump(book, f, ensure_ascii=False, indent=1)
        f.write("\n")
    n_q = sum(1 for d in book["duas"] if "ayah" in d)
    print(f"tayyor: {OUT} — {len(book['duas'])} duo ({n_q} tasi Qur'ondan), {len(book['categories'])} bo'lim")


if __name__ == "__main__":
    main()
