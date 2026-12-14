namespace SurveyAPI.DTOs
{
    public class QuestionCreateDto
    {
        public int SurveyId { get; set; }
        public string QuestionText { get; set; } = "";
        public string QuestionType { get; set; } = "";
        public bool IsRequired { get; set; }
        public int OrderNumber { get; set; }
    }
}