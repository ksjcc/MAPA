package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.plan.PlanTextUtils;
import com.web.yunpicturebackend.agent.plan.QueryTermExtractor;

/**
 * 自然语言需求 → 短关键词 / 全文布尔查询串的规则拆词测试。
 * <p>
 * 这条规则必须在文本大模型不可用时也能把整句拆成图库描述里真实出现的短词，
 * 否则 PlanValidator 会给出 keywords=[]，关键词召回直接空转。
 */
class QueryTermExtractorTest {

  private static final String QUERY = "找一个一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上";

  @Test
  @DisplayName("自然语言找图需求能拆出描述里的具象短词，而不是整句")
  void extractConcreteTermsFromNaturalLanguage() {
    List<String> terms = QueryTermExtractor.extract(QUERY);

    assertTrue(terms.contains("绿色羽毛"), "应包含颜色+物体短语: " + terms);
    assertTrue(terms.contains("紫色眼圈"), "应包含「的」前面的修饰语: " + terms);
    assertTrue(terms.contains("鸽子"), "应包含中心名词: " + terms);
    assertTrue(terms.contains("香蕉"), "应包含第二个物体: " + terms);
    assertTrue(terms.contains("剥开的香蕉"), "应包含完整宾语短语: " + terms);
    assertFalse(terms.contains(QUERY), "不能把整句原始需求当 SQL 关键词: " + terms);
    assertFalse(terms.stream().anyMatch(term -> term.contains("找一个") || term.contains("站在")),
        "口语指令和动作词应被剥离: " + terms);

    for (String term : terms) {
      assertTrue(PlanTextUtils.isUsableSqlKeyword(term, QUERY),
          "拆出的词必须通过 SQL 关键词安全校验: " + term);
    }
  }

  @Test
  @DisplayName("全文查询串使用短语 BOOLEAN 查询，避免整句自然语言模式")
  void buildBooleanFulltextQuery() {
    String query = QueryTermExtractor.buildBooleanFulltextQuery(QUERY);

    assertTrue(query.contains("\"绿色羽毛\""), query);
    assertTrue(query.contains("\"紫色眼圈\""), query);
    assertTrue(query.contains("\"鸽子\""), query);
    assertTrue(query.contains("\"香蕉\""), query);
    assertFalse(query.contains("找一个"), "整句指令不应进入全文查询串: " + query);
    assertFalse(query.contains(QUERY), "不能把整句放进 FULLTEXT: " + query);
  }

  @Test
  @DisplayName("短查询本身就是关键词时也能保留")
  void shortQueryItselfIsKept() {
    List<String> terms = QueryTermExtractor.extract("香蕉");
    assertTrue(terms.contains("香蕉"), terms.toString());
  }

  @Test
  @DisplayName("容器+内容结构：绿色的篮子里面有苹果 → 篮子、苹果两个中心词，绿色作为修饰语")
  void extractContainmentConcepts() {
    String query = "找一个绿色的篮子里面有苹果";

    List<String> terms = QueryTermExtractor.extract(query);
    assertTrue(terms.contains("篮子"), "关键词不能只剩颜色: " + terms);
    assertTrue(terms.contains("苹果"), "关键词不能丢掉内容物: " + terms);
    assertTrue(terms.contains("绿色"), "关键词应保留修饰语: " + terms);

    List<QueryTermExtractor.QueryConcept> concepts = QueryTermExtractor.extractConcepts(query);
    assertEquals(2, concepts.size(), "应拆成 篮子 和 苹果 两个核心要素: " + concepts);
    assertTrue(concepts.stream().anyMatch(concept ->
        "篮子".equals(concept.head()) && concept.modifiers().contains("绿色")), concepts.toString());
    assertTrue(concepts.stream().anyMatch(concept -> "苹果".equals(concept.head())),
        concepts.toString());
  }

  @Test
  @DisplayName("鸽子示例拆出三个中心词，修饰语不进入硬门禁")
  void extractPigeonConcepts() {
    List<QueryTermExtractor.QueryConcept> concepts =
        QueryTermExtractor.extractConcepts(QUERY);

    assertEquals(3, concepts.size(), concepts.toString());
    assertTrue(concepts.stream().anyMatch(concept -> "绿色羽毛".equals(concept.head())),
        concepts.toString());
    assertTrue(concepts.stream().anyMatch(concept ->
        "鸽子".equals(concept.head()) && concept.modifiers().contains("紫色眼圈")),
        concepts.toString());
    assertTrue(concepts.stream().anyMatch(concept ->
        "香蕉".equals(concept.head()) && concept.modifiers().contains("剥开")),
        concepts.toString());
  }
}
