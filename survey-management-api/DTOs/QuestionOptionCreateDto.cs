namespace SurveyAPI.DTOs
{
    public class QuestionOptionCreateDto
    {
        public int QuestionId { get; set; }
        public string OptionText { get; set; } = "";
    }
}