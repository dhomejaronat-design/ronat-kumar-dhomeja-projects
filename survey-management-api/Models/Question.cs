namespace SurveyAPI.Models
{
    public class Question
    {
        public int Id { get; set; }
        public int SurveyId { get; set; }
        public string QuestionText { get; set; } = "";
        public string QuestionType { get; set; } = "";
        public bool IsRequired { get; set; }
        public int OrderNumber { get; set; }

        public Survey? Survey { get; set; }
        public List<QuestionOption> QuestionOptions { get; set; } = new();
    }
}