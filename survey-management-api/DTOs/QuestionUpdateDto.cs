namespace SurveyAPI.DTOs
{
    public class QuestionUpdateDto
    {
        public string QuestionText { get; set; } = "";
        public string QuestionType { get; set; } = "";
        public bool IsRequired { get; set; }
        public int OrderNumber { get; set; }
    }
}