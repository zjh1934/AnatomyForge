package com.anatomyforge.domain

import kotlinx.serialization.Serializable

/** 全工程共用一个结构主键；中文名按《人体解剖学名词》自录，内容用于医学教育。 */
@Serializable
data class Structure(
    val fma: String,
    val zhCn: String,
    val en: String,
    val system: String,
    val region: String,
    val function: String,
    val clinical: String,
    val parentFma: String? = null,
    val meshRef: String? = null,
)

/** 十二系统分层，图谱首页与 3D 图层开关共用这一份顺序。 */
@Serializable
enum class BodySystem(val zhCn: String, val en: String) {
    LOCOMOTOR("运动系统", "Locomotor system"),
    DIGESTIVE("消化系统", "Digestive system"),
    RESPIRATORY("呼吸系统", "Respiratory system"),
    CIRCULATORY("循环系统", "Circulatory system"),
    URINARY("泌尿系统", "Urinary system"),
    NERVOUS("神经系统", "Nervous system"),
    ENDOCRINE("内分泌系统", "Endocrine system"),
    REPRODUCTIVE("生殖系统", "Reproductive system"),
    SENSORY("感觉器官", "Sensory organs"),
    LYMPHATIC("淋巴与免疫", "Lymphatic & immune"),
    INTEGUMENT("皮肤与附属器", "Integumentary system"),
    CAVITY("腹膜与体腔", "Peritoneum & cavities"),
}
