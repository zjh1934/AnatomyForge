package com.anatomyforge.domain

/** 资产来源倒置：离线包 / APK 内 / CDN / AI 生成四种来源可替换 */
interface StructureRepository { fun findByFma(fma: String): Structure?; fun search(q: String): List<Structure> }
interface QuizRepository { fun randomByChapter(chapter: String, n: Int): List<String> }
interface AssetRepository { fun verifySha256(ref: String): Boolean }
