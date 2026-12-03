"""把 human-atlas 的界面文案翻成中文。

上游是 Vite 静态站，文案散在 TSX 的文本节点、属性与常量里。按成熟做法在
构建期对源码做精确片段替换，产出原生中文页面，React 重渲染不会把中文冲掉。
字典逐条对账，上游改了哪句会当场报出来，方便跟着更新。

结构名与 FMA 编号保留解剖学标准英文术语，检索、详情与在线全量同一套叫法。
"""

import sys
from pathlib import Path

PAGE: dict[str, str] = {
    "INTERACTIVE ANATOMY": "交互式人体解剖",
    "<h1>Human Atlas<": "<h1>人体图谱<",
    " modeled pieces ": " 个可点结构 ",
    'aria-label="Explorer panels"': 'aria-label="探索面板"',
    'aria-label="Search anatomy"': 'aria-label="搜索解剖结构"',
    "<span>Find a structure</span>": "<span>查找结构</span>",
    'aria-label="About this atlas"': 'aria-label="关于本图谱"',
    'aria-label="Anatomical layers"': 'aria-label="解剖系统层"',
    "<span>Systems</span>": "<span>系统</span>",
    'aria-label="Close systems"': 'aria-label="收起系统"',
    ">All</Button>": ">全部</Button>",
    ">Skeleton</Button>": ">骨骼</Button>",
    ">Organs</Button>": ">内脏</Button>",
    "title={`Show only ${s.name.toLowerCase()}`}": "title={`只看${s.name}`}",
    "aria-label={`Show ${s.name.toLowerCase()}`}": "aria-label={`显示${s.name}`}",
    " pieces visible": " 个结构可见",
    ">Hide all</Button>": ">全部隐藏</Button>",
    'aria-label="Find anatomy"': 'aria-label="查找解剖结构"',
    'aria-label="Close search"': 'aria-label="收起搜索"',
    'placeholder="Heart, femur, cranial nerve…"': 'placeholder="心脏、股骨、脑神经…"',
    'aria-label="Search named anatomical structures"': 'aria-label="搜索已命名解剖结构"',
    ">No structures match your search.</ComboboxEmpty>": ">没有匹配的结构。</ComboboxEmpty>",
    "{c.elements.length} {c.elements.length===1?'piece':'pieces'}": "{c.elements.length} 个结构",
    "'Showing up to 80 matches. Refine your search to find smaller structures.'":
        "'最多显示 80 条结果，输入更具体的名称可以定位细小结构。'",
    "'Start with a major organ, or search every named structure.'":
        "'从主要脏器开始，也可以搜索全部已命名结构。'",
    'aria-label="Camera controls"': 'aria-label="视角控制"',
    "title={`${v} view`} aria-label={`${v} view`}": 'title="切换视角" aria-label="切换视角"',
    "aria-label={state.rotate?'Pause rotation':'Rotate body'}":
        "aria-label={state.rotate?'暂停旋转':'自动旋转'}",
    'title="Auto rotate"': 'title="自动旋转"',
    'aria-label="Reset view and layers"': 'aria-label="复位视角与系统层"',
    'title="Reset"': 'title="复位"',
    "'SELECTED STRUCTURE'": "'已选结构'",
    "'ANATOMICAL INVENTORY'": "'结构总览'",
    "'SEPARATED STRUCTURES'": "'展开的结构'",
    "'ADULT HUMAN · MALE'": "'成年男性 · 人体'",
    'aria-label="Open system layers"': 'aria-label="打开系统层"',
    ">Explode anatomy</label>": ">展开人体</label>",
    "<span>Assembled</span><span>Every piece</span>": "<span>合拢</span><span>全部展开</span>",
    'aria-label="Assemble and reset"': 'aria-label="合拢并复位"',
    "<span>Reset</span>": "<span>复位</span>",
    "state.explode>.8?'Drag to pan':'Drag to orbit'": "state.explode>.8?'拖动平移':'拖动旋转'",
    " <b>·</b> Pinch to zoom <b>·</b> Tap to inspect":
        " <b>·</b> 双指缩放 <b>·</b> 点一下看详情",
    ">Source & credits <ArrowUpRight": ">来源与署名 <ArrowUpRight",
    "<strong>Preparing the anatomy</strong>": "<strong>正在准备人体模型</strong>",
    "<span>{progress}% · Loading {atlas?.parts.length.toLocaleString()??'2,234'} pieces</span>":
        "<span>{progress}% · 已载入 {atlas?.parts.length.toLocaleString()??'2,234'} 个结构</span>",
    ">Reload viewer</Button>": ">重新加载</Button>",
    "??'ANATOMY'": "??'解剖结构'",
    "throw new Error('The anatomy catalogue could not be loaded.')":
        "throw new Error('解剖结构索引未能载入。')",
    ">System overview · structure identified from source anatomy</span>":
        ">系统概览 · 结构源自原始解剖数据</span>",
    "<span>Atlas reference<strong>": "<span>图谱编号<strong>",
    "<span>Selected pieces<strong>": "<span>已选结构<strong>",
    "<h3>Included structures</h3>": "<h3>包含的结构</h3>",
    "And {selectedParts.length-50} more modeled pieces.":
        "另有 {selectedParts.length-50} 个结构。",
    ">View anatomical source <ArrowUpRight": ">查看解剖数据来源 <ArrowUpRight",
    "{state.isolate?'Show surrounding anatomy':'Isolate structure'}":
        "{state.isolate?'显示周围结构':'单独看这个结构'}",
    ">Clear selection</Button>": ">清除选择</Button>",
    ">SOURCE & SCOPE</div>": ">来源与范围</div>",
    ">A body, revealed.</SheetTitle>": ">把人体一层层看清楚。</SheetTitle>",
    ">Explore the adult male reference anatomy from BodyParts3D.</SheetDescription>":
        ">基于 BodyParts3D 成年男性参考人体，逐层探索。</SheetDescription>",
    "<strong>Male · BodyParts3D</strong>": "<strong>成年男性 · BodyParts3D</strong>",
    "2,234 individual meshes and 3,432 named concepts from an adult male reference anatomy.":
        "2234 个独立网格、3432 个已命名概念，来自成年男性参考人体。",
    "This reference does not contain every human structure or variation. Named concepts can contain multiple pieces; each source mesh is rendered once.":
        "这份参考模型并未涵盖人体所有结构与变异。一个命名概念可对应多个网格，每个原始网格只渲染一次。",
    "Colors and system groupings are designed for exploration. The geometry is simplified for the web, and short explanations provide general educational context. This is an anatomical reference, not a diagnostic or surgical tool.":
        "配色与系统分组为便于观察而整理；几何为网页浏览做了简化，简短说明提供教学背景。本图谱用于解剖学习。",
    "<h3>Source</h3>": "<h3>数据来源</h3>",
    "BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International.":
        "BodyParts3D © The Database Center for Life Science，依 CC BY 4.0 国际许可使用。",
    ">Dataset license <ArrowUpRight": ">数据集许可 <ArrowUpRight",
    ">Original geometry & metadata <ArrowUpRight": ">原始几何与元数据 <ArrowUpRight",
    ">Read the source publication <ArrowUpRight": ">阅读原始论文 <ArrowUpRight",
}

ANATOMY: dict[str, str] = {
    "name:'Skeleton'": "name:'骨骼'",
    "name:'Muscles'": "name:'肌肉'",
    "name:'Heart'": "name:'心脏'",
    "name:'Sensory organs'": "name:'感觉器官'",
    "name:'Arteries'": "name:'动脉'",
    "name:'Veins'": "name:'静脉'",
    "name:'Nervous system'": "name:'神经系统'",
    "name:'Respiratory'": "name:'呼吸系统'",
    "name:'Digestive'": "name:'消化系统'",
    "name:'Urinary'": "name:'泌尿系统'",
    "name:'Lymphatic'": "name:'淋巴系统'",
    "name:'Endocrine'": "name:'内分泌系统'",
    "name:'Reproductive'": "name:'生殖系统'",
    "name:'Body surface'": "name:'体表'",
    "name:'Connective tissue'": "name:'结缔组织'",
    "Bones form the supporting framework of the body, protect organs, and provide attachment points for muscles. Their internal tissue also stores minerals and produces blood cells.":
        "骨构成身体支架，保护脏器并为肌肉提供附着点；骨组织还储存矿物质、生成血细胞。",
    "Skeletal muscles generate movement by pulling on their attachments. Together with tendons, they move joints, stabilize posture, and produce heat.":
        "骨骼肌牵拉附着点产生运动，与肌腱一起活动关节、维持姿势并产热。",
    "The heart is a muscular pump with four chambers. Its valves direct blood forward through the pulmonary and systemic circuits.":
        "心脏是有四个腔的肌性泵，瓣膜让血液沿肺循环与体循环单向流动。",
    "These structures contribute to special senses, including sight, hearing, and balance. Their specialized tissues detect stimuli and work with the nervous system to convey information.":
        "这些结构承担视觉、听觉与平衡等特殊感觉，特化组织感受刺激并由神经系统传递信息。",
    "The heart drives blood through the circulation. Arteries carry blood away from the heart to supply tissues or, in the pulmonary circuit, to the lungs.":
        "心脏推动血液循环，动脉把血液从心脏送往全身组织，肺循环里送往肺部。",
    "Veins return blood toward the heart. Superficial and deep networks collect blood from the tissues; the pulmonary veins bring oxygenated blood back from the lungs.":
        "静脉把血液送回心脏，浅深两层网络收集组织回流血，肺静脉把含氧血从肺带回。",
    "The brain, spinal cord, and peripheral nerves carry and process signals. They support sensation, movement, coordination, and automatic regulation of body functions.":
        "脑、脊髓与周围神经传递并处理信号，支撑感觉、运动、协调与内脏功能的自动调节。",
    "The airways conduct air to the lungs, where oxygen and carbon dioxide move between air and blood. Breathing depends on pressure changes produced by respiratory muscles.":
        "气道把空气送到肺，氧与二氧化碳在肺泡和血液之间交换；呼吸靠呼吸肌造成的压力变化完成。",
    "The digestive tract breaks down food, absorbs nutrients and water, and moves waste onward. Accessory organs contribute bile and digestive enzymes.":
        "消化道分解食物、吸收营养与水分并排出残渣，附属器官提供胆汁和消化酶。",
    "The kidneys filter blood and regulate fluid, electrolyte, and acid–base balance. Urine travels through the ureters to the bladder and exits through the urethra.":
        "肾过滤血液，调节水、电解质与酸碱平衡；尿液经输尿管入膀胱，再由尿道排出。",
    "Lymphatic vessels return excess tissue fluid to the circulation. Lymph nodes and other lymphoid organs support immune surveillance and responses.":
        "淋巴管把多余组织液送回循环，淋巴结与其他淋巴器官承担免疫监视和应答。",
    "Endocrine organs release hormones into the blood to coordinate processes such as metabolism, growth, stress responses, and reproduction.":
        "内分泌器官把激素释放入血，协调代谢、生长、应激与生殖等过程。",
    "The male reproductive structures represented here contribute to sperm production, maturation, transport, and the production of sex hormones.":
        "这里呈现的男性生殖结构负责精子的生成、成熟、运输与性激素分泌。",
    "The body surface provides an outer anatomical reference. The integumentary system forms a protective barrier and contributes to sensation and temperature regulation.":
        "体表提供外层解剖参照，形成保护屏障，并参与感觉与体温调节。",
    "Cartilage, ligaments, and other connective tissues support, connect, and separate structures. Their roles include stabilizing joints and distributing mechanical loads.":
        "软骨、韧带等结缔组织支撑、连接并分隔结构，稳定关节、分散机械负荷。",
    "A muscular pump in the chest. Its right side sends blood to the lungs; its left side sends blood through the systemic circulation.":
        "胸腔里的肌性泵。右侧把血送往肺，左侧把血送往全身循环。",
    "A large organ beneath the right side of the diaphragm. It processes absorbed nutrients, produces bile, and synthesizes many proteins carried in the blood.":
        "右膈下的大器官，处理吸收来的营养、分泌胆汁，并合成多种血浆蛋白。",
    "The central organ of the nervous system. Its interconnected regions support perception, movement, memory, language, and the regulation of bodily functions.":
        "神经系统的中枢，各区域相互联系，支撑感知、运动、记忆、语言与身体功能调节。",
    "A muscular chamber between the esophagus and small intestine. It stores and mixes food with acid and enzymes before releasing it into the duodenum.":
        "食管与小肠之间的肌性囊，储存食物并与胃酸、酶混合，再送入十二指肠。",
    "A lymphoid organ in the upper left abdomen. It filters blood, removes aging blood cells, and participates in immune responses.":
        "左上腹的淋巴器官，过滤血液、清除衰老血细胞并参与免疫应答。",
    "An abdominal organ with digestive and endocrine roles. It supplies enzymes to the small intestine and releases hormones including insulin and glucagon.":
        "兼具消化与内分泌功能的腹腔器官，向小肠提供酶，并分泌胰岛素、胰高血糖素等激素。",
    "A muscular reservoir in the pelvis that stores urine arriving from the kidneys through the ureters.":
        "盆腔里的肌性储尿囊，汇集由肾经输尿管送来的尿液。",
    "The main airway connecting the larynx to the bronchi. Its cartilage supports keep the airway open during breathing.":
        "连接喉与支气管的主气道，软骨支架让呼吸时气道保持通畅。",
    "A broad muscle separating the chest and abdomen. When it contracts, it increases chest volume and helps draw air into the lungs.":
        "分隔胸腹的宽大肌肉，收缩时扩大胸腔，帮助把空气吸入肺。",
}

SCENE: dict[str, str] = {
    "This browser could not start the 3D viewer. Please try a browser with WebGL enabled.":
        "当前浏览器无法启动 3D 查看器，请换用支持 WebGL 的浏览器。",
    "Could not assemble anatomy geometry.": "解剖几何组装失败。",
    "The 3D session was paused by your device. Reload to continue.":
        "设备暂停了 3D 会话，重新加载即可继续。",
}

DOWNLOAD: dict[str, str] = {
    "An anatomy file could not be loaded.": "解剖模型文件未能载入。",
    "An anatomy file was incomplete. Please reload the viewer.":
        "解剖模型文件不完整，请重新加载查看器。",
}

HTML: dict[str, str] = {
    '<html lang="en" >': '<html lang="zh-CN" >',
    "<title>Human Atlas</title>": "<title>层见 · 人体图谱</title>",
    'content="An interactive atlas of the human body. Explore named anatomical structures, reveal organ systems, and inspect individual parts in 3D."':
        'content="三维人体图谱：逐层查看解剖结构、切换系统、单独观察每个结构。"',
}

PLAN = {
    "app/page.tsx": PAGE,
    "app/anatomy.ts": ANATOMY,
    "app/scene.tsx": SCENE,
    "app/model-download.ts": DOWNLOAD,
    "web/index.html": HTML,
}


def localize(root: Path) -> None:
    total = 0
    for rel, table in PLAN.items():
        path = root / rel
        text = path.read_text(encoding="utf-8")
        for source, target in table.items():
            count = text.count(source)
            if count == 0:
                raise SystemExit(f"文案未命中，上游可能改过：{rel} → {source[:60]}")
            text = text.replace(source, target)
            total += count
        path.write_text(text, encoding="utf-8")
        print(f"{rel}：{len(table)} 条")
    print(f"共替换 {total} 处界面文案")


if __name__ == "__main__":
    localize(Path(sys.argv[1]))
